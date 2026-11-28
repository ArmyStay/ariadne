from pathlib import Path
from PIL import Image

root = Path(__file__).resolve().parents[1]
frame_dir = root / "docs" / "shots" / "loop"
names = [
    "01-home.png",
    "02-receipt.png",
    "03-amount-kept.png",
    "04-close-day.png",
    "05-record.png",
    "06-trip-card.png",
]
frames = []
for name in names:
    path = frame_dir / name
    if not path.is_file():
        raise SystemExit(f"Missing frame: {path}")
    with Image.open(path) as source:
        image = source.convert("RGB")
        width = 360
        height = round(image.height * width / image.width)
        image = image.resize((width, height), Image.Resampling.LANCZOS)
        frames.append(image.quantize(colors=128, method=Image.Quantize.FASTOCTREE))

out = root / "docs" / "shots" / "demo-loop.gif"
frames[0].save(
    out,
    save_all=True,
    append_images=frames[1:],
    duration=[1400, 1100, 1300, 1400, 1400, 1800],
    loop=0,
    optimize=True,
    disposal=2,
)
print(f"wrote {out.relative_to(root)} ({out.stat().st_size:,} bytes)")
