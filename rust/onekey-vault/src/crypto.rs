use base64::{engine::general_purpose::STANDARD as B64, Engine};
use chacha20poly1305::{
    aead::{Aead, KeyInit},
    ChaCha20Poly1305, Nonce,
};
use hkdf::Hkdf;
use rand_core::{OsRng, RngCore};
use sha2::Sha256;
use thiserror::Error;
use zeroize::{Zeroize, Zeroizing};

#[derive(Debug, Error)]
pub enum VaultError {
    #[error("encryption failed")]
    EncryptFailed,
    #[error("decryption failed or ciphertext tampered")]
    DecryptFailed,
    #[error("invalid ciphertext encoding")]
    InvalidEncoding,
}

/// Zero-knowledge local ChaCha20-Poly1305 AEAD vault cipher.
/// Key material is derived via HKDF-SHA256 from an Android Keystore StrongBox hardware seed
/// and automatically zeroized on drop.
pub struct VaultCrypto {
    key: Zeroizing<[u8; 32]>,
}

impl VaultCrypto {
    /// Derives a domain-separated 256-bit AEAD key from the hardware Keystore seed.
    pub fn from_master_seed(master_seed: &[u8], domain_info: &[u8]) -> Self {
        let hk = Hkdf::<Sha256>::new(Some(b"1-Key::ZeroTracking::Vault::v1"), master_seed);
        let mut okm = Zeroizing::new([0u8; 32]);
        let _ = hk.expand(domain_info, &mut okm[..]);
        Self { key: okm }
    }

    /// Generates an ephemeral random in-memory session key (used when hardware seed isn't persisted).
    pub fn ephemeral() -> Self {
        let mut seed = Zeroizing::new([0u8; 32]);
        OsRng.fill_bytes(&mut seed[..]);
        Self::from_master_seed(&seed[..], b"ephemeral-session")
    }

    /// Encrypts plaintext bytes with a fresh 96-bit CSPRNG nonce and returns base64(nonce || ciphertext || tag).
    pub fn encrypt_to_b64(&self, plaintext: &[u8]) -> Result<String, VaultError> {
        let cipher = ChaCha20Poly1305::new((&*self.key).into());
        let mut nonce_bytes = [0u8; 12];
        OsRng.fill_bytes(&mut nonce_bytes);
        let nonce = Nonce::from_slice(&nonce_bytes);

        let mut ct = cipher
            .encrypt(nonce, plaintext)
            .map_err(|_| VaultError::EncryptFailed)?;

        let mut packed = Vec::with_capacity(12 + ct.len());
        packed.extend_from_slice(&nonce_bytes);
        packed.append(&mut ct);
        Ok(B64.encode(packed))
    }

    /// Decrypts a base64(nonce || ciphertext || tag) payload and verifies authentication tag.
    pub fn decrypt_from_b64(&self, encoded: &str) -> Result<Vec<u8>, VaultError> {
        let raw = B64.decode(encoded).map_err(|_| VaultError::InvalidEncoding)?;
        if raw.len() < 12 + 16 {
            return Err(VaultError::InvalidEncoding);
        }
        let (nonce_bytes, ct) = raw.split_at(12);
        let cipher = ChaCha20Poly1305::new((&*self.key).into());
        let nonce = Nonce::from_slice(nonce_bytes);
        cipher
            .decrypt(nonce, ct)
            .map_err(|_| VaultError::DecryptFailed)
    }
}

impl Drop for VaultCrypto {
    fn drop(&mut self) {
        self.key.zeroize();
    }
}
