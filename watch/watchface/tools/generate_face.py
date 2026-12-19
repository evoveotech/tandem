#!/usr/bin/env python3
"""Generate res/raw/watchface.xml — "Bridge Ultra", a Modular Ultra-style WFF face.

Layout constants mirror the reference photo on a 450x450 canvas. Regenerate with:
    python3 tools/generate_face.py > ../src/main/res/raw/watchface.xml
"""

ORANGE = "#FFFF4A00"
TICK_MINOR = "#59FFFFFF"
TICK_MAJOR = "#B3FFFFFF"
NUMERAL = "#FFC9CED6"
WHITE = "#FFFFFFFF"
RING_TRACK = "#33FFFFFF"


def tick(angle: int, major: bool, orange: bool) -> str:
    length = 16 if major else 10
    thick = 3 if major else 2
    color = ORANGE if orange else (TICK_MAJOR if major else TICK_MINOR)
    a = "" if angle == 0 else f' angle="{angle}"'
    return (
        f'    <PartDraw x="0" y="0" width="450" height="450"{a} pivotX="0.5" pivotY="0.5">\n'
        f'      <Line startX="225" startY="6" endX="225" endY="{6 + length}">\n'
        f'        <Stroke color="{color}" thickness="{thick}" cap="ROUND" />\n'
        f"      </Line>\n"
        f"    </PartDraw>\n"
    )


def numeral(angle: int, text: str) -> str:
    transform = "" if angle == 0 else f'        <Transform target="angle" value="{angle}" />\n'
    return (
        f'    <Group name="num_{text}_{angle}" x="0" y="0" width="450" height="450" pivotX="0.5" pivotY="0.5">\n'
        f'      <PartText x="200" y="30" width="50" height="24">\n'
        f'        <Text align="CENTER">\n'
        f'          <Font family="SYNC_TO_DEVICE" size="16" color="{NUMERAL}">{text}</Font>\n'
        f"        </Text>\n"
        f"      </PartText>\n"
        + transform
        + "    </Group>\n"
    )


def bezel() -> str:
    out = []
    for a in range(0, 360, 6):
        major = a % 30 == 0
        orange = 126 <= a <= 168 or 192 <= a <= 234
        out.append(tick(a, major, orange))

    for angle, label in [
        (330, "500"), (300, "400"), (270, "300"), (240, "200"), (210, "100"),
        (30, "150"), (60, "120"), (90, "90"), (120, "60"), (150, "30"),
    ]:
        out.append(numeral(angle, label))
    return "".join(out)


def ranged_ring(box: int) -> str:
    """Ranged-value complication body: dim track + orange progress arc + value text."""
    return f"""      <Complication type="RANGED_VALUE">
        <PartDraw x="0" y="0" width="{box}" height="{box}">
          <Arc centerX="{box // 2}" centerY="{box // 2}" width="{box - 14}" height="{box - 14}" startAngle="-90" endAngle="270">
            <Stroke color="{RING_TRACK}" thickness="4" cap="ROUND" />
          </Arc>
          <Arc centerX="{box // 2}" centerY="{box // 2}" width="{box - 14}" height="{box - 14}" startAngle="-90" endAngle="270">
            <Stroke color="{ORANGE}" thickness="4" cap="ROUND" />
            <Transform target="endAngle" value="360.0 * (([COMPLICATION.RANGED_VALUE] - [COMPLICATION.RANGED_MIN]) / ([COMPLICATION.RANGED_MAX] - [COMPLICATION.RANGED_MIN])) - 90" />
          </Arc>
        </PartDraw>
        <PartText x="0" y="{box // 2 - 10}" width="{box}" height="20">
          <Text align="CENTER" ellipsis="TRUE">
            <Font family="SYNC_TO_DEVICE" size="13" weight="BOLD" color="{WHITE}">
              <Template>%s<Parameter expression="[COMPLICATION.RANGED_VALUE]" /></Template>
            </Font>
          </Text>
        </PartText>
      </Complication>
"""


def slot_text_body(w: int, h: int, icon_size: int = 16) -> str:
    if icon_size > 0:
        ix = (w - icon_size) // 2
        short = f"""      <Complication type="SHORT_TEXT">
        <PartImage x="{ix}" y="2" width="{icon_size}" height="{icon_size}">
          <Image resource="[COMPLICATION.MONOCHROMATIC_IMAGE]" />
        </PartImage>
        <PartText x="0" y="{icon_size + 4}" width="{w}" height="{h - icon_size - 4}">
          <Text align="CENTER" ellipsis="TRUE">
            <Font family="SYNC_TO_DEVICE" size="15" color="{WHITE}">
              <Template>%s<Parameter expression="[COMPLICATION.TEXT]" /></Template>
            </Font>
          </Text>
        </PartText>
      </Complication>
"""
    else:
        short = f"""      <Complication type="SHORT_TEXT">
        <PartText x="0" y="{h // 2 - 10}" width="{w}" height="20">
          <Text align="CENTER" ellipsis="TRUE">
            <Font family="SYNC_TO_DEVICE" size="15" color="{WHITE}">
              <Template>%s<Parameter expression="[COMPLICATION.TEXT]" /></Template>
            </Font>
          </Text>
        </PartText>
      </Complication>
"""
    return short + f"""      <Complication type="LONG_TEXT">
        <PartText x="0" y="{h // 2 - 11}" width="{w}" height="22">
          <Text align="CENTER" ellipsis="TRUE">
            <Font family="SYNC_TO_DEVICE" size="13" color="{WHITE}">
              <Template>%s<Parameter expression="[COMPLICATION.LONG_TEXT]" /></Template>
            </Font>
          </Text>
        </PartText>
      </Complication>
"""


def image_body(w: int, h: int, res: str) -> str:
    iw = min(28, min(w, h) - 8)
    ctype = res.strip("[]").split(".")[-1]
    return f"""      <Complication type="{ctype}">
        <PartImage x="{(w - iw) // 2}" y="{(h - iw) // 2}" width="{iw}" height="{iw}">
          <Image resource="{res}" />
        </PartImage>
      </Complication>
"""


SLOTS = []


def complication_slot(
    slot_id: int,
    name: str,
    x: int,
    y: int,
    w: int,
    h: int,
    types: str,
    default_provider: str,
    default_type: str,
    bodies: str,
    oval: bool = False,
) -> None:
    bound = (
        f'      <BoundingOval x="0" y="0" width="{w}" height="{h}" />'
        if oval
        else f'      <BoundingBox x="0" y="0" width="{w}" height="{h}" />'
    )
    SLOTS.append(
        f"""    <ComplicationSlot x="{x}" y="{y}" width="{w}" height="{h}" slotId="{slot_id}"
        name="{name}" displayName="{name}" supportedTypes="{types}" isCustomizable="TRUE">
{bound}
      <DefaultProviderPolicy defaultSystemProvider="{default_provider}" defaultSystemProviderType="{default_type}" />
{bodies}    </ComplicationSlot>
"""
    )


def build_slots() -> str:
    # Tiny red-badge dot (top centre) — system unread-count provider renders a dot-ish badge.
    complication_slot(
        1, "Unread badge", 252, 108, 16, 16,
        "MONOCHROMATIC_IMAGE", "UNREAD_NOTIFICATION_COUNT", "MONOCHROMATIC_IMAGE",
        image_body(16, 16, "[COMPLICATION.MONOCHROMATIC_IMAGE]"),
    )
    # Top-centre app/icon slot (green glyph in photo).
    complication_slot(
        2, "Top icon", 202, 122, 46, 46,
        "SMALL_IMAGE MONOCHROMATIC_IMAGE", "APP_SHORTCUTS", "SMALL_IMAGE",
        image_body(46, 46, "[COMPLICATION.SMALL_IMAGE]")
        + image_body(46, 46, "[COMPLICATION.MONOCHROMATIC_IMAGE]"),
    )
    # Top-right circular slot → Bridge Compass provider.
    complication_slot(
        3, "Compass", 282, 112, 80, 80,
        "PHOTO_IMAGE RANGED_VALUE SHORT_TEXT LONG_TEXT MONOCHROMATIC_IMAGE", "WATCH_BATTERY", "RANGED_VALUE",
        '      <Complication type="PHOTO_IMAGE">\n'
        '        <PartImage x="0" y="0" width="80" height="80">\n'
        '          <Image resource="[COMPLICATION.PHOTO_IMAGE]" />\n'
        "        </PartImage>\n"
        "      </Complication>\n"
        + ranged_ring(80)
        + slot_text_body(80, 80)
        + image_body(80, 80, "[COMPLICATION.MONOCHROMATIC_IMAGE]"),
        oval=True,
    )
    # Wide weather strip (current temp + hi/lo + 5-hour forecast) → Bridge Weather provider.
    complication_slot(
        4, "Forecast", 28, 238, 394, 84,
        "PHOTO_IMAGE LONG_TEXT SHORT_TEXT", "DAY_AND_DATE", "SHORT_TEXT",
        '      <Complication type="PHOTO_IMAGE">\n'
        '        <PartImage x="0" y="0" width="394" height="84">\n'
        '          <Image resource="[COMPLICATION.PHOTO_IMAGE]" />\n'
        "        </PartImage>\n"
        "      </Complication>\n"
        + slot_text_body(394, 84),
    )
    # Bottom-left circular slot → Bridge Rings provider.
    complication_slot(
        5, "Activity rings", 66, 322, 76, 76,
        "PHOTO_IMAGE RANGED_VALUE SHORT_TEXT LONG_TEXT MONOCHROMATIC_IMAGE", "DAILY_STEPS", "RANGED_VALUE",
        '      <Complication type="PHOTO_IMAGE">\n'
        '        <PartImage x="0" y="0" width="76" height="76">\n'
        '          <Image resource="[COMPLICATION.PHOTO_IMAGE]" />\n'
        "        </PartImage>\n"
        "      </Complication>\n"
        + ranged_ring(76)
        + slot_text_body(76, 76)
        + image_body(76, 76, "[COMPLICATION.MONOCHROMATIC_IMAGE]"),
        oval=True,
    )
    # Bottom-centre yellow app-icon slot.
    complication_slot(
        6, "App icon", 199, 328, 52, 52,
        "SMALL_IMAGE MONOCHROMATIC_IMAGE", "APP_SHORTCUTS", "SMALL_IMAGE",
        image_body(52, 52, "[COMPLICATION.SMALL_IMAGE]")
        + image_body(52, 52, "[COMPLICATION.MONOCHROMATIC_IMAGE]"),
    )
    # Bottom-right circular slot (sunrise/sunset-style dual value in photo).
    complication_slot(
        7, "Sun dial", 308, 322, 76, 76,
        "PHOTO_IMAGE RANGED_VALUE SHORT_TEXT LONG_TEXT MONOCHROMATIC_IMAGE", "SUNRISE_SUNSET", "SHORT_TEXT",
        '      <Complication type="PHOTO_IMAGE">\n'
        '        <PartImage x="0" y="0" width="76" height="76">\n'
        '          <Image resource="[COMPLICATION.PHOTO_IMAGE]" />\n'
        "        </PartImage>\n"
        "      </Complication>\n"
        + ranged_ring(76)
        + slot_text_body(76, 76)
        + image_body(76, 76, "[COMPLICATION.MONOCHROMATIC_IMAGE]"),
        oval=True,
    )
    # Elevation readout "≈ +66 M" → Bridge Elevation provider.
    complication_slot(
        8, "Elevation", 150, 390, 150, 28,
        "PHOTO_IMAGE SHORT_TEXT", "WATCH_BATTERY", "SHORT_TEXT",
        '      <Complication type="PHOTO_IMAGE">\n'
        '        <PartImage x="0" y="0" width="150" height="28">\n'
        '          <Image resource="[COMPLICATION.PHOTO_IMAGE]" />\n'
        "        </PartImage>\n"
        "      </Complication>\n"
        '      <Complication type="SHORT_TEXT">\n'
        '        <PartText x="0" y="4" width="150" height="20">\n'
        '          <Text align="CENTER" ellipsis="TRUE">\n'
        f'            <Font family="SYNC_TO_DEVICE" size="15" color="{WHITE}">\n'
        "              <Template>%s<Parameter expression=\"[COMPLICATION.TEXT]\" /></Template>\n"
        "            </Font>\n"
        "          </Text>\n"
        "        </PartText>\n"
        "      </Complication>\n",
    )
    return "".join(SLOTS)


def face() -> str:
    return f"""<?xml version="1.0" encoding="utf-8"?>
<WatchFace width="450" height="450">
  <Scene backgroundColor="#000000">

    <!-- Elevation bezel: mirrored FT (left) / M (right) scales, orange accents at bottom -->
{bezel()}
    <!-- Unit labels (kept upright for readability at the bottom of the dial) -->
    <PartText x="118" y="392" width="36" height="22">
      <Text align="CENTER">
        <Font family="SYNC_TO_DEVICE" size="15" color="{NUMERAL}">FT</Font>
      </Text>
    </PartText>
    <PartText x="298" y="392" width="36" height="22">
      <Text align="CENTER">
        <Font family="SYNC_TO_DEVICE" size="15" color="{NUMERAL}">M</Font>
      </Text>
    </PartText>

    <!-- Top-left date disc: weekday over day number -->
    <PartDraw x="0" y="0" width="450" height="450">
      <Ellipse x="118" y="100" width="80" height="80">
        <Fill color="#1AFFFFFF" />
      </Ellipse>
    </PartDraw>
    <PartText x="118" y="110" width="80" height="18">
      <Text align="CENTER">
        <Font family="SYNC_TO_DEVICE" size="14" weight="BOLD" color="{ORANGE}">
          <Template>%s<Parameter expression="[DAY_OF_WEEK_S]" /></Template>
        </Font>
      </Text>
    </PartText>
    <PartText x="118" y="128" width="80" height="42">
      <Text align="CENTER">
        <Font family="SYNC_TO_DEVICE" size="30" weight="BOLD" color="{WHITE}">
          <Template>%s<Parameter expression="[DAY]" /></Template>
        </Font>
      </Text>
    </PartText>

    <!-- Big digital time: white hh:mm + orange :ss seconds tail -->
    <DigitalClock x="0" y="0" width="450" height="450">
      <TimeText x="0" y="136" width="450" height="98" format="hh:mm"
        hourFormat="SYNC_TO_DEVICE" align="CENTER">
        <Font family="SYNC_TO_DEVICE" size="86" weight="BOLD" color="{WHITE}" />
      </TimeText>
      <TimeText x="356" y="160" width="60" height="62" format="ss" align="START">
        <Font family="SYNC_TO_DEVICE" size="50" weight="BOLD" color="{ORANGE}" />
      </TimeText>
    </DigitalClock>
    <PartText x="336" y="166" width="22" height="56">
      <Text align="CENTER">
        <Font family="SYNC_TO_DEVICE" size="50" weight="BOLD" color="{ORANGE}">:</Font>
      </Text>
    </PartText>

{build_slots()}  </Scene>
</WatchFace>
"""


if __name__ == "__main__":
    print(face(), end="")
