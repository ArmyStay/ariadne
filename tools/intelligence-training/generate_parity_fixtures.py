#!/usr/bin/env python3
"""Generate 40 parity fixtures and Python reference predictions for Ariadne Sense."""

import json
from pathlib import Path
import numpy as np

from export_model import quantize_and_export
from features import text_to_buckets

ROOT = Path(__file__).resolve().parent
PROJECT_ROOT = ROOT.parents[1]
PARITY_DIR = PROJECT_ROOT / "core" / "intelligence" / "src" / "commonTest" / "resources" / "parity"
PARITY_DIR.mkdir(parents=True, exist_ok=True)

FIXTURES = {
    "01_empty.txt": "",
    "02_spaces.txt": "   \n\t  \r\n   ",
    "03_newlines.txt": "\n\n\n\n\n\n",
    "04_single_char.txt": "a",
    "05_single_char_upper.txt": "Z",
    "06_digits_only.txt": "1234567890",
    "07_single_word.txt": "starbucks",
    "08_two_words.txt": "cafe latte",
    "09_mixed_case.txt": "HoTeL MaRrIoTt InTeRnAtIoNaL",
    "10_punctuation_heavy.txt": "***!!$$$##@@%^^&&()[]{}//\\||",
    "11_emoji_only.txt": "☕🍕🍔🥐✈️🏨🛒",
    "12_emoji_with_words.txt": "☕ Morning Espresso & Croissant 🥐 at Blue Bottle",
    "13_devanagari_only.txt": "होटल ताज महल मुंबई",
    "14_devanagari_with_english.txt": "होटल ताज Taj Hotel Mumbai room charge 4500",
    "15_japanese_kanji_kana.txt": "東京メトロ 新宿駅 切符",
    "16_japanese_romaji.txt": "Tokyo Metro Shinjuku Station Ticket 1-day pass",
    "17_accented_french.txt": "Café de Flore Boulevard Saint-Germain Paris croque-monsieur",
    "18_german_umlauts.txt": "München Hauptbahnhof Deutsche Bahn ICE Fahrkarte Übernachtung",
    "19_spanish_diacritics.txt": "Pastelería y Panadería San José empanadas café con leche",
    "20_polish_receipt.txt": "Biedronka Sp. z o.o. chleb mleko woda sok jabłkowy paragon fiskalny",
    "21_thai_script.txt": "ร้านอาหาร ต้มยำกุ้ง กรุงเทพ",
    "22_arabic_script.txt": "فندق ماريوت الرياض غرفة رقم ٣٠٤",
    "23_chinese_receipt.txt": "北京全聚德烤鸭店 餐饮发票 烤鸭一套",
    "24_fullwidth_unicode.txt": "ＳＴＡＲＢＵＣＫＳ　ＣＯＦＦＥＥ　１２３４",
    "25_unicode_ligatures.txt": "ﬁrst-aid oﬃcial reﬂect ﬂight",
    "26_short_receipt_food.txt": "Burger King #4921\nWhopper Combo 8.99\nDiet Coke 2.19\nTotal 11.18",
    "27_short_receipt_transport.txt": "Uber Trip Receipt\nPickup: Airport Terminal 2\nDropoff: Hotel\nFare: 34.50 EUR",
    "28_short_receipt_lodging.txt": "Hilton Garden Inn\nRoom 412 - 2 Nights\nCity Tax 14.00\nTotal 284.00 USD",
    "29_short_receipt_shopping.txt": "Zara Flagship Store\nSlim Fit Jeans 49.95\nCotton T-Shirt 19.95\nTotal 69.90",
    "30_short_receipt_groceries.txt": "Carrefour Express\nMineral Water 1.5L 0.85\nBaguette 1.10\nTotal 1.95 EUR",
    "31_short_receipt_activities.txt": "Musée du Louvre\nBillet d'entrée Adulte\n17.00 EUR\nAudioguide 5.00 EUR",
    "32_short_receipt_health.txt": "Boots Pharmacy\nParacetamol 500mg 2.49\nBandages sterile 4.50\nTotal 6.99 GBP",
    "33_short_receipt_other.txt": "Currency Exchange Kiosk\nCommission Fee 5.00 EUR\nSIM Card 10GB 20.00 EUR",
    "34_line_breaks_everywhere.txt": "C\na\nf\ne\n \nL\na\nt\nt\ne",
    "35_repeated_tokens.txt": "taxi taxi taxi taxi taxi taxi meter fare taxi",
    "36_special_characters_in_merchant.txt": "A & B / C - D @ E # F $ G % H * I",
    "37_large_2kb_receipt.txt": "\n".join([f"Item Line {i:03d}   Category Product Description Code #{i*13}   {(i*1.75):.2f}" for i in range(50)]) + "\nTOTAL EUR 2500.00",
    "38_multilingual_mixed.txt": "Tokyo 東京 Shinjuku Cafe カフェ Latte 450 JPY Uber ウーバー",
    "39_json_like_text.txt": "{\"merchant\": \"Uber BV\", \"amount\": 24.50, \"currency\": \"EUR\"}",
    "40_control_chars_and_nulls.txt": "Bistro\u0000Paris\u0001\u0002Lunch\u001fSpecial",
}


def softmax(x):
    e_x = np.exp(x - np.max(x))
    return (e_x / e_x.sum()).tolist()


def main():
    print(f"Generating {len(FIXTURES)} fixtures in {PARITY_DIR}...")
    for filename, content in FIXTURES.items():
        (PARITY_DIR / filename).write_text(content, encoding="utf-8")

    meta_file = ROOT / "exported" / "meta.json"
    weights_file = ROOT / "exported" / "weights.bin"

    with open(meta_file, "r", encoding="utf-8") as f:
        meta = json.load(f)

    weights_bytes = weights_file.read_bytes()
    num_classes = meta["num_classes"]
    num_buckets = meta["num_buckets"]
    scales = np.array(meta["scales"], dtype=np.float32)
    zero_points = np.array(meta["zero_points"], dtype=np.int32)
    bias_ints = np.array(meta["bias_ints"], dtype=np.int32)
    weights = np.frombuffer(weights_bytes, dtype=np.int8).reshape((num_classes, num_buckets))

    manifest = []
    for filename, content in FIXTURES.items():
        buckets = text_to_buckets(content)

        # Exact formula:
        # Score_int[c] = bias_int[c] + sum_i (weight_int8[c, b_i] - zp[c])
        if len(buckets) == 0:
            score_int = bias_ints.copy()
        else:
            w_sub = weights[:, buckets].astype(np.int32)  # shape (K, len(buckets))
            diff = w_sub - zero_points[:, None]
            score_int = bias_ints + np.sum(diff, axis=1)

        scores_float = score_int.astype(np.float32) * scales
        probabilities = softmax(scores_float)

        manifest.append({
            "fixture": filename,
            "buckets_count": len(buckets),
            "score_int": score_int.tolist(),
            "probabilities": probabilities,
            "predicted_class": meta["classes"][int(np.argmax(probabilities))],
        })

    manifest_path = PARITY_DIR / "parity_manifest.json"
    with open(manifest_path, "w", encoding="utf-8") as f:
        json.dump(manifest, f, indent=2)

    print(f"Wrote parity manifest with {len(manifest)} cases to {manifest_path.name}")


if __name__ == "__main__":
    main()
