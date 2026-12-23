"""Render preview images, check the download QR and package the finished posters."""

import argparse
import base64
from io import BytesIO
import json
from pathlib import Path
import subprocess
import sys
from urllib.parse import urlsplit
import zipfile

from PIL import Image

ROOT = Path(__file__).resolve().parent
NAMES = [
    "01-随记清单", "02-数量与单位", "03-保存与重置", "04-搜索与桌面",
    "05-隐私与备份", "06-下载与安装",
]


def check_qr(image, url):
    import zxingcpp

    decoded = zxingcpp.read_barcode(image)
    if decoded is None or decoded.text != url:
        raise ValueError("二维码识别失败，请缩短网址后再试。")


def qr_image(url):
    from reportlab.graphics.barcode import qrencoder as qr

    code = qr.QRCode(None, qr.QRErrorCorrectLevel.Q)
    code.addData(url)
    code.make()
    count = code.getModuleCount()
    grid = Image.new("RGB", (count + 8,) * 2, "white")
    for y in range(count):
        for x in range(count):
            if code.isDark(y, x):
                grid.putpixel((x + 4, y + 4), (14, 14, 14))
    image = grid.resize(((count + 8) * 16,) * 2, Image.Resampling.NEAREST)
    check_qr(image, url)
    stream = BytesIO()
    image.save(stream, format="PNG")
    return base64.b64encode(stream.getvalue()).decode("ascii")


def load_share(source):
    # Never echo private lines to the terminal or interpolate them into commands.
    if source.stat().st_size > 4096:
        raise ValueError("分享配置过长。")
    lines = [s.strip() for s in source.read_text(encoding="utf-8-sig").splitlines()]
    if len(lines) != 4 or not all(lines):
        raise ValueError("分享文件应包含四行。无需提取码时请在第三行填一个短横线。")
    title, url, pin, comment = lines
    parsed = urlsplit(url)
    if (parsed.scheme != "https" or not parsed.hostname or parsed.username is not None
            or not url.isascii() or any(c.isspace() for c in url)):
        raise ValueError("第二行请填完整的 HTTPS 网址，非 ASCII 字符请先做 URL 编码。")
    if pin == "-":
        pin = ""
    if len(pin) > 8 or (pin and not (pin.isascii() and pin.isalnum())):
        raise ValueError("提取码最多支持 8 位英文字母或数字。")
    if len(url) > 75 or max(len(title), len(comment)) > 40:
        raise ValueError("请使用简短的分享网址与说明。")
    return {"lines": [title, url, comment], "pin": pin, "png": qr_image(url)}


def preview(images, folder):
    width, height, gap = 450, 600, 18
    rows = (len(images) + 2) // 3
    sheet = Image.new("RGB", (3 * width + 4 * gap, rows * (height + gap) + gap), "#aaaaa7")
    for i, path in enumerate(images):
        with Image.open(path) as image:
            if image.size != (1800, 2400):
                raise ValueError("图片尺寸异常。")
            image.verify()
        with Image.open(path) as image:
            image = image.convert("RGB")
            image.resize((750, 1000), Image.Resampling.LANCZOS).save(folder / f"{i + 1}.png")
            sheet.paste(
                image.resize((width, height), Image.Resampling.LANCZOS),
                ((i % 3) * (width + gap) + gap, (i // 3) * (height + gap) + gap),
            )
    sheet.save(folder / "preview.jpg", quality=92, subsampling=0)


def verify_share_poster(path, url):
    with Image.open(path) as poster:
        check_qr(poster, url)
        for width in (1080, 720, 450):
            scaled = poster.convert("RGB").resize((width, width * 4 // 3), Image.Resampling.LANCZOS)
            sample = BytesIO()
            scaled.save(sample, format="JPEG", quality=75)
            sample.seek(0)
            with Image.open(sample) as image:
                check_qr(image, url)
    print("二维码与输入网址一致，已核对原图及三档压缩图。")


def package(images, folder, share):
    files = list(images)
    if share:
        title, url, comment = share["lines"]
        pin = share["pin"]
        message = folder / "分享文案.txt"
        lines = [title, url] + ([f"提取码 {pin}"] if pin else []) + [comment]
        message.write_text("\n".join(lines) + "\n", encoding="utf-8")
        files.append(message)
    archive = folder / "随记清单-功能介绍与使用须知.zip"
    with zipfile.ZipFile(archive, "w", compression=zipfile.ZIP_DEFLATED) as z:
        for path in files:
            z.write(path, path.name)
    with zipfile.ZipFile(archive) as z:
        if len(z.namelist()) != len(files) or z.testzip() is not None:
            raise ValueError("压缩包校验失败。")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--share-file", type=Path, help="附加第六页的本地 UTF-8 分享配置")
    args = parser.parse_args()
    share = load_share(args.share_file) if args.share_file else None
    names = NAMES if share else NAMES[:5]
    folder = ROOT / "build" / ("private" if share else "public")
    destination = folder / "images"
    destination.mkdir(parents=True, exist_ok=True)
    payload = {"destination": str(destination), "names": names, "share": share}
    subprocess.run(
        ["node", "render.cjs"], cwd=ROOT, check=True,
        input=json.dumps(payload).encode("utf-8"),
    )
    images = [destination / f"{name}.png" for name in names]
    if share:
        verify_share_poster(images[-1], share["lines"][1])
    preview(images, folder)
    package(images, folder, share)
    print("生成完成。请检查", folder.relative_to(ROOT))


if __name__ == "__main__":
    try:
        main()
    except (ValueError, OSError, subprocess.CalledProcessError) as error:
        print(f"生成失败。{error}", file=sys.stderr)
        sys.exit(1)
