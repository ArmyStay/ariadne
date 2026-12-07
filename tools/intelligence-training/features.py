"""Feature extraction specification for Ariadne Sense.

Pinned parity constants:
- Normalizer: Unicode NFKC, then lowercase.
- Tokenizer: regex `[a-z0-9]+` extracting word tokens.
- Char n-grams: 3, 4, 5 over `_`-joined tokens.
- Hash: FNV-1a 32-bit unsigned, bucket = hash % 65536.
- Feature prefix: 'w:' for word tokens, 'c:' for char n-grams.
- Spec hash: SHA-256 of canonical specification string.
"""

import hashlib
import re
import unicodedata

NUM_BUCKETS = 65536
CHAR_NGRAM_MIN = 3
CHAR_NGRAM_MAX = 5
SPEC_STRING = "AriadneSense-v1:NFKC-lower:[a-z0-9]+:ngrams-3-5:fnv1a-32:65536"
SPEC_HASH = hashlib.sha256(SPEC_STRING.encode("utf-8")).hexdigest()[:16]

TOKEN_PATTERN = re.compile(r"[a-z0-9]+")


def normalize_text(text: str) -> str:
    """Unicode NFKC normalization followed by locale-invariant lowercase."""
    if not text:
        return ""
    return unicodedata.normalize("NFKC", text).lower()


def tokenize(text: str) -> list[str]:
    """Extract `[a-z0-9]+` words from normalized text."""
    normalized = normalize_text(text)
    if not normalized:
        return []
    return TOKEN_PATTERN.findall(normalized)


def extract_features(text: str, merchant: str | None = None) -> list[str]:
    """Extract word and char n-gram features from text and optional merchant."""
    combined = f"{merchant}\n{text}" if merchant else (text or "")
    tokens = tokenize(combined)
    if not tokens:
        return []

    features: list[str] = []
    # 1. Word tokens
    for token in tokens:
        features.append(f"w:{token}")

    # 2. Char n-grams over '_'-joined tokens
    joined = "_".join(tokens)
    length = len(joined)
    for n in range(CHAR_NGRAM_MIN, CHAR_NGRAM_MAX + 1):
        if length >= n:
            for i in range(length - n + 1):
                features.append(f"c:{joined[i:i+n]}")

    return features


def fnv1a_32(data: bytes) -> int:
    """32-bit unsigned FNV-1a hash."""
    h = 0x811C9DC5
    for b in data:
        h = (h ^ b) & 0xFFFFFFFF
        h = (h * 0x01000193) & 0xFFFFFFFF
    return h


def hash_feature(feature: str, num_buckets: int = NUM_BUCKETS) -> int:
    """Hash a feature string into a bucket in [0, num_buckets - 1]."""
    return fnv1a_32(feature.encode("utf-8")) % num_buckets


def text_to_buckets(text: str, merchant: str | None = None, num_buckets: int = NUM_BUCKETS) -> list[int]:
    """Convert text directly into a list of feature buckets."""
    feats = extract_features(text, merchant)
    return [hash_feature(f, num_buckets) for f in feats]
