"""ai06 visual identity: one place for colours, fonts and frame settings.

Colour language (viewers learn to "read" it):
  data / inputs  -> BLUE
  the AI / model -> PURPLE
  output/answers -> AMBER
  mistakes       -> RED
  correct        -> GREEN
"""

BG = "#0B0F1A"
TEXT = "#F8FAFC"
MUTED = "#94A3B8"
BLUE = "#3B82F6"
PURPLE = "#8B5CF6"
AMBER = "#F59E0B"
RED = "#EF4444"
GREEN = "#22C55E"
GRID = "#1E293B"

FONT = "Inter"  # installed in CI via fonts-inter; Pango falls back if missing

# Vertical 9:16 reel. 1 Manim unit = 120 px.
FRAME = {
    "pixel_width": 1080,
    "pixel_height": 1920,
    "frame_width": 9.0,
    "frame_height": 16.0,
    "frame_rate": 30,
}

# Visuals live in the upper/middle part; the bottom band is reserved for captions.
SAFE_TOP = 6.6
SAFE_BOTTOM = -3.6

VOICE = "en-GB-RyanNeural"
VOICE_RATE = "+6%"
VOICE_PITCH = "-2Hz"

SIGNATURE = "See it. Simplify it. Solve it. That's SSS."
