/// Inline smart math & unit evaluator!
/// Type `245*18=` or `(120+45)/3=` or `100km to mi=` or `72f to c=` anywhere and get instant results on the suggestion bar.
pub fn evaluate_inline(text_before_cursor: &str) -> Option<(String, String)> {
    let trimmed = text_before_cursor.trim_end();
    let expr = trimmed.strip_suffix('=')?.trim();
    if expr.is_empty() {
        return None;
    }

    // Try unit conversion first (e.g., "100km to mi", "72 f to c")
    if let Some(conv) = try_unit_conversion(expr) {
        return Some(conv);
    }

    // Extract trailing arithmetic token expression from sentence (e.g. "total is 24*7")
    let math_slice = extract_trailing_math(expr)?;
    // Require at least one operator so plain numbers like "42=" don't spam suggestions
    if !math_slice
        .chars()
        .any(|c| matches!(c, '+' | '-' | '*' | '/' | '^' | '%'))
    {
        return None;
    }

    let val = eval_arithmetic(math_slice)?;
    if !val.is_finite() {
        return None;
    }
    let formatted = format_number(val);
    Some((format!("= {}", formatted), formatted))
}

fn extract_trailing_math(s: &str) -> Option<&str> {
    let bytes = s.as_bytes();
    let mut start = bytes.len();
    while start > 0 {
        let b = bytes[start - 1];
        let ok = b.is_ascii_digit()
            || matches!(b, b'+' | b'-' | b'*' | b'/' | b'^' | b'%' | b'.' | b'(' | b')' | b' ');
        if ok {
            start -= 1;
        } else {
            break;
        }
    }
    let slice = s[start..].trim();
    if slice.is_empty() {
        None
    } else {
        Some(slice)
    }
}

fn format_number(v: f64) -> String {
    if (v - v.round()).abs() < 1e-9 && v.abs() < 1e15 {
        format!("{}", v.round() as i64)
    } else {
        let s = format!("{:.4}", v);
        s.trim_end_matches('0').trim_end_matches('.').to_string()
    }
}

fn try_unit_conversion(expr: &str) -> Option<(String, String)> {
    let lower = expr.to_lowercase();
    let (lhs, rhs) = lower.rsplit_once(" to ")?;
    let to_unit = rhs.trim();

    // Parse trailing "<num><unit>" from lhs
    let lhs_trim = lhs.trim();
    let split_idx = lhs_trim
        .rfind(|c: char| !(c.is_ascii_alphanumeric() || c == '.' || c == '-'))
        .map(|i| i + 1)
        .unwrap_or(0);
    let token = &lhs_trim[split_idx..];

    let num_end = token
        .find(|c: char| !(c.is_ascii_digit() || c == '.' || c == '-'))
        .unwrap_or(token.len());
    let num: f64 = token[..num_end].trim().parse().ok()?;
    let from_unit = token[num_end..].trim();

    let (result, suffix) = match (from_unit, to_unit) {
        ("km", "mi" | "miles") => (num * 0.621371, "mi"),
        ("mi" | "miles", "km") => (num * 1.60934, "km"),
        ("kg", "lb" | "lbs") => (num * 2.20462, "lb"),
        ("lb" | "lbs", "kg") => (num * 0.453592, "kg"),
        ("cm", "in" | "inch") => (num / 2.54, "in"),
        ("in" | "inch", "cm") => (num * 2.54, "cm"),
        ("m", "ft" | "feet") => (num * 3.28084, "ft"),
        ("ft" | "feet", "m") => (num * 0.3048, "m"),
        ("c", "f") => (num * 9.0 / 5.0 + 32.0, "°F"),
        ("f", "c") => ((num - 32.0) * 5.0 / 9.0, "°C"),
        ("gb", "mb") => (num * 1024.0, "MB"),
        ("mb", "gb") => (num / 1024.0, "GB"),
        _ => return None,
    };

    let formatted = format!("{} {}", format_number(result), suffix);
    Some((format!("= {}", formatted), formatted))
}

/// Safe recursive-descent arithmetic parser (zero panics, bounded recursion).
struct Parser<'a> {
    src: &'a [u8],
    pos: usize,
    depth: usize,
}

fn eval_arithmetic(expr: &str) -> Option<f64> {
    let mut p = Parser {
        src: expr.as_bytes(),
        pos: 0,
        depth: 0,
    };
    let val = p.parse_expr()?;
    p.skip_ws();
    if p.pos == p.src.len() {
        Some(val)
    } else {
        None
    }
}

impl<'a> Parser<'a> {
    fn skip_ws(&mut self) {
        while self.pos < self.src.len() && self.src[self.pos] == b' ' {
            self.pos += 1;
        }
    }

    fn peek(&mut self) -> Option<u8> {
        self.skip_ws();
        self.src.get(self.pos).copied()
    }

    fn parse_expr(&mut self) -> Option<f64> {
        let mut lhs = self.parse_term()?;
        while let Some(op) = self.peek() {
            match op {
                b'+' => {
                    self.pos += 1;
                    lhs += self.parse_term()?;
                }
                b'-' => {
                    self.pos += 1;
                    lhs -= self.parse_term()?;
                }
                _ => break,
            }
        }
        Some(lhs)
    }

    fn parse_term(&mut self) -> Option<f64> {
        let mut lhs = self.parse_power()?;
        while let Some(op) = self.peek() {
            match op {
                b'*' => {
                    self.pos += 1;
                    lhs *= self.parse_power()?;
                }
                b'/' => {
                    self.pos += 1;
                    let rhs = self.parse_power()?;
                    if rhs.abs() < 1e-15 {
                        return None;
                    }
                    lhs /= rhs;
                }
                b'%' => {
                    self.pos += 1;
                    let rhs = self.parse_power()?;
                    if rhs.abs() < 1e-15 {
                        return None;
                    }
                    lhs %= rhs;
                }
                _ => break,
            }
        }
        Some(lhs)
    }

    fn parse_power(&mut self) -> Option<f64> {
        let base = self.parse_unary()?;
        if self.peek() == Some(b'^') {
            self.pos += 1;
            let exp = self.parse_unary()?;
            Some(base.powf(exp))
        } else {
            Some(base)
        }
    }

    fn parse_unary(&mut self) -> Option<f64> {
        if self.depth > 32 {
            return None;
        }
        match self.peek()? {
            b'+' => {
                self.pos += 1;
                self.parse_unary()
            }
            b'-' => {
                self.pos += 1;
                Some(-self.parse_unary()?)
            }
            b'(' => {
                self.pos += 1;
                self.depth += 1;
                let v = self.parse_expr()?;
                self.depth -= 1;
                if self.peek() == Some(b')') {
                    self.pos += 1;
                    Some(v)
                } else {
                    None
                }
            }
            _ => self.parse_number(),
        }
    }

    fn parse_number(&mut self) -> Option<f64> {
        self.skip_ws();
        let start = self.pos;
        let mut saw_dot = false;
        while self.pos < self.src.len() {
            let b = self.src[self.pos];
            if b.is_ascii_digit() {
                self.pos += 1;
            } else if b == b'.' && !saw_dot {
                saw_dot = true;
                self.pos += 1;
            } else {
                break;
            }
        }
        if self.pos == start {
            return None;
        }
        std::str::from_utf8(&self.src[start..self.pos]).ok()?.parse().ok()
    }
}
