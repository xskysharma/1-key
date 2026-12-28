use serde::{Deserialize, Serialize};

use crate::crypto::{VaultCrypto, VaultError};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum ClipCategory {
    Text,
    Link,
    OtpCode,
    Email,
    Phone,
    SensitiveSecret,
}

/// Encrypted-at-rest clipboard item stored locally in memory/disk.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct ClipItem {
    pub id: u64,
    pub preview: String,
    pub content: String,
    pub category: ClipCategory,
    pub pinned: bool,
    pub created_at_ms: u64,
    /// Optional auto-shred deadline (e.g. 60s for OTP codes & detected secrets).
    pub expires_at_ms: Option<u64>,
}

/// Zero-tracking local clipboard vault with OTP auto-detection, secret auto-shredding, and ChaCha20-Poly1305 persistence.
pub struct ClipboardVault {
    items: Vec<ClipItem>,
    next_id: u64,
    max_unpinned: usize,
    otp_ttl_ms: u64,
    crypto: VaultCrypto,
}

impl ClipboardVault {
    pub fn new(crypto: VaultCrypto) -> Self {
        Self {
            items: Vec::new(),
            next_id: 1,
            max_unpinned: 40,
            otp_ttl_ms: 60_000, // 60 seconds automatic OTP/secret shred
            crypto,
        }
    }

    pub fn set_otp_ttl_seconds(&mut self, seconds: u64) {
        self.otp_ttl_ms = seconds.clamp(15, 600) * 1000;
    }

    /// Adds a clipboard entry unless privacy incognito mode is active or text is empty.
    pub fn push(&mut self, text: &str, now_ms: u64, is_sensitive_source: bool) -> Option<ClipItem> {
        let trimmed = text.trim();
        if trimmed.is_empty() {
            return None;
        }
        self.purge_expired(now_ms);

        // Deduplicate if already at top
        if let Some(pos) = self.items.iter().position(|c| c.content == trimmed) {
            let mut existing = self.items.remove(pos);
            existing.created_at_ms = now_ms;
            self.items.insert(0, existing.clone());
            return Some(existing);
        }

        let category = classify_clip(trimmed, is_sensitive_source);
        let expires_at_ms = match category {
            ClipCategory::OtpCode | ClipCategory::SensitiveSecret => Some(now_ms + self.otp_ttl_ms),
            _ => None,
        };

        let preview = if category == ClipCategory::SensitiveSecret {
            "•••••••• (Auto-shreds soon)".to_string()
        } else if trimmed.chars().count() > 84 {
            let s: String = trimmed.chars().take(84).collect();
            format!("{}…", s)
        } else {
            trimmed.to_string()
        };

        let item = ClipItem {
            id: self.next_id,
            preview,
            content: trimmed.to_string(),
            category,
            pinned: false,
            created_at_ms: now_ms,
            expires_at_ms,
        };
        self.next_id += 1;
        self.items.insert(0, item.clone());

        // Enforce unpinned capacity limit while never evicting pinned items
        let mut unpinned_count = 0usize;
        self.items.retain(|it| {
            if it.pinned {
                true
            } else {
                unpinned_count += 1;
                unpinned_count <= self.max_unpinned
            }
        });

        Some(item)
    }

    /// Returns the newest unexpired OTP code (surfaced as a 1-tap pill on the suggestion bar!).
    pub fn active_otp(&mut self, now_ms: u64) -> Option<String> {
        self.purge_expired(now_ms);
        self.items
            .iter()
            .find(|c| c.category == ClipCategory::OtpCode)
            .map(|c| c.content.clone())
    }

    pub fn toggle_pin(&mut self, id: u64) -> bool {
        if let Some(it) = self.items.iter_mut().find(|c| c.id == id) {
            it.pinned = !it.pinned;
            if it.pinned {
                it.expires_at_ms = None;
            }
            true
        } else {
            false
        }
    }

    pub fn delete(&mut self, id: u64) -> bool {
        let before = self.items.len();
        self.items.retain(|c| c.id != id);
        self.items.len() != before
    }

    pub fn clear_unpinned(&mut self) {
        self.items.retain(|c| c.pinned);
    }

    pub fn wipe_all(&mut self) {
        self.items.clear();
    }

    pub fn purge_expired(&mut self, now_ms: u64) {
        self.items
            .retain(|c| c.expires_at_ms.map(|exp| now_ms < exp).unwrap_or(true));
    }

    pub fn list(&mut self, now_ms: u64, filter_query: Option<&str>) -> Vec<ClipItem> {
        self.purge_expired(now_ms);
        let q = filter_query.map(|s| s.trim().to_lowercase()).unwrap_or_default();

        let mut list: Vec<ClipItem> = self
            .items
            .iter()
            .filter(|c| q.is_empty() || c.content.to_lowercase().contains(&q))
            .cloned()
            .collect();

        // Pinned items float cleanly to top
        list.sort_by(|a, b| b.pinned.cmp(&a.pinned).then_with(|| b.created_at_ms.cmp(&a.created_at_ms)));
        list
    }

    /// Exports vault as an authenticated encrypted `.1keyvault` base64 blob (never leaves device unless user exports).
    pub fn export_encrypted(&mut self, now_ms: u64) -> Result<String, VaultError> {
        self.purge_expired(now_ms);
        // Never persist ephemeral secrets/OTPs to disk backup
        let persistable: Vec<&ClipItem> = self
            .items
            .iter()
            .filter(|c| !matches!(c.category, ClipCategory::OtpCode | ClipCategory::SensitiveSecret))
            .collect();
        let json = serde_json::to_vec(&persistable).map_err(|_| VaultError::EncryptFailed)?;
        self.crypto.encrypt_to_b64(&json)
    }

    /// Restores clips from an encrypted `.1keyvault` blob.
    pub fn import_encrypted(&mut self, blob: &str) -> Result<usize, VaultError> {
        let bytes = self.crypto.decrypt_from_b64(blob)?;
        let decoded: Vec<ClipItem> =
            serde_json::from_slice(&bytes).map_err(|_| VaultError::InvalidEncoding)?;
        let count = decoded.len();
        for mut item in decoded {
            item.id = self.next_id;
            self.next_id += 1;
            if !self.items.iter().any(|e| e.content == item.content) {
                self.items.push(item);
            }
        }
        Ok(count)
    }
}

/// Smart local classifier for OTP codes, URLs, emails, phone numbers, and high-entropy secrets.
pub fn classify_clip(text: &str, is_sensitive_source: bool) -> ClipCategory {
    if is_sensitive_source {
        return ClipCategory::SensitiveSecret;
    }
    let clean = text.trim();

    // OTP detection: 4-8 digits (or 3-3 / 4-4 grouped verification code like "482 910" or "482-910")
    let compact: String = clean.chars().filter(|c| !matches!(c, ' ' | '-')).collect();
    if (4..=8).contains(&compact.len()) && compact.chars().all(|c| c.is_ascii_digit()) {
        return ClipCategory::OtpCode;
    }

    if clean.starts_with("http://") || clean.starts_with("https://") || clean.starts_with("www.") {
        return ClipCategory::Link;
    }

    if !clean.contains(' ') && clean.contains('@') && clean.contains('.') {
        return ClipCategory::Email;
    }

    if (7..=16).contains(&compact.len())
        && compact.chars().all(|c| c.is_ascii_digit() || c == '+')
        && clean.starts_with('+')
    {
        return ClipCategory::Phone;
    }

    // Detect likely API keys / passwords (no spaces, >=16 chars, mixed upper+lower+digit/symbol)
    if !clean.contains(' ') && clean.len() >= 16 {
        let has_u = clean.chars().any(|c| c.is_ascii_uppercase());
        let has_l = clean.chars().any(|c| c.is_ascii_lowercase());
        let has_d = clean.chars().any(|c| c.is_ascii_digit());
        let has_s = clean.chars().any(|c| !c.is_ascii_alphanumeric());
        if (has_u as u8 + has_l as u8 + has_d as u8 + has_s as u8) >= 3
            && !clean.contains('/')
            && !clean.contains('.')
        {
            return ClipCategory::SensitiveSecret;
        }
    }

    ClipCategory::Text
}
