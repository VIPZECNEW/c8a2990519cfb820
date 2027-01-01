"""Brand fixes applied to the disassembled dex trees (sm, sm6-sm9, extra).

1. Invite fallback link: https://telegram.org/dl -> https://irogram.cv/dl
   (hardcoded in ContactsController.getInviteText / NewContactBottomSheet;
   the Persian InviteText strings already carry the IroGram link, but the
   English/Arabic built-ins use this argument).
2. QR centre logo: TelegramQRCodeWriter gets the IroGram launcher icon via
   Bridge.qrWriter instead of R.raw.qr_logo, and QRCodeBottomSheet
   setCenterAnimation(R.raw.qr_code_logo) calls become Bridge.qrSheet.

Missing patterns only warn: which dex a class lands in can shift between
base APKs, and a warning in the build log beats a broken build.
"""
from pathlib import Path
import re

ROOTS = [Path(d) for d in ("sm", "sm6", "sm7", "sm8", "sm9", "extra")]
B = "Lcv/irogram/android/Bridge;->"
counts = {"invite": 0, "qrWriter": 0, "qrSheet": 0}

for root in ROOTS:
    if not root.is_dir():
        continue
    for p in root.rglob("*.smali"):
        s = p.read_text(errors="ignore")
        orig = s
        s, n = re.subn(r'"https://telegram\.org/dl"', '"https://irogram.cv/dl"', s)
        counts["invite"] += n
        s, n = re.subn(
            r'invoke-virtual \{(\w+), \w+\}, Lorg/telegram/ui/Components/QRCodeBottomSheet;->setCenterAnimation\(I\)V',
            r'invoke-static {\1}, ' + B + 'qrSheet(Ljava/lang/Object;)V', s)
        counts["qrSheet"] += n
        if p.name == "TelegramQRCodeWriter.smali" and "qrWriter" not in s:
            # hook the constructor: after super.<init>, set the centre drawable
            s, n = re.subn(
                r'(\.method public constructor <init>\(\)V.*?invoke-direct \{p0\}, Ljava/lang/Object;-><init>\(\)V)',
                r'\1\n    invoke-static {p0}, ' + B + 'qrWriter(Ljava/lang/Object;)V',
                s, count=1, flags=re.S)
            counts["qrWriter"] += n
        if s != orig:
            p.write_text(s)

for key, n in counts.items():
    print(f"brand_strings: {key} x{n}" + ("" if n else "  WARNING: pattern not found in any dex tree"))
