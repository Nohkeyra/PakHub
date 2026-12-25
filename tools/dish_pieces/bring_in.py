"""Takes a new, larger photo of a dish into the menu, in the place of the picture that is there.

    python3 tools/dish_pieces/bring_in.py <dish> <photo>

The photo shows the same dish on a flat dark ground. It is laid exactly over the old picture, whose clean outline is
kept. Writes assets/dishes/cutouts/<dish>.webp and, for a dish in recipes.py, the sharp copy pictures/<dish>.webp that
cut.py works from. Needs numpy, opencv and pillow.
"""
import sys
from pathlib import Path

import cv2
import numpy as np
from PIL import Image

from recipes import DISHES

HERE = Path(__file__).resolve().parent
CUTOUTS = HERE.parents[1] / "app/src/main/assets/dishes/cutouts"
N = 1536


def grey(picture):
    return cv2.GaussianBlur(cv2.cvtColor(picture, cv2.COLOR_RGB2GRAY), (0, 0), 2)


def lay_over(photo, old):
    """Moves the photo to where the old picture lies; says how far apart they were."""
    find = cv2.SIFT_create(6000)
    a, da = find.detectAndCompute(grey(photo), None)
    b, db = find.detectAndCompute(grey(old), None)
    same = [m for m, n in cv2.BFMatcher().knnMatch(da, db, k=2) if m.distance < 0.7 * n.distance]
    move, good = cv2.estimateAffinePartial2D(np.float32([a[m.queryIdx].pt for m in same]), np.float32([b[m.trainIdx].pt for m in same]),
                                      ransacReprojThreshold=4)
    corners = np.array([[0, 0, 1], [N, 0, 1], [0, N, 1], [N, N, 1]], float)
    away = np.abs(corners @ move.T - corners[:, :2]).max()
    print(f"{int(good.sum())} of {len(same)} points agree, moved at most {away:.1f} dots of {N}")
    return cv2.warpAffine(photo, move, (N, N), flags=cv2.INTER_LANCZOS4, borderMode=cv2.BORDER_REPLICATE)


def join(photo, old, size):
    """The new photo inside, the old edge around it: the ground of the photo never shows."""
    new = cv2.resize(photo, (size, size), interpolation=cv2.INTER_AREA).astype(float)
    old = cv2.resize(old, (size, size), interpolation=cv2.INTER_LANCZOS4)
    rim = max(3, size // 100)
    # The whole dish in one outline: the old picture is thin in places in the middle, and nothing may show through there.
    outline, _ = cv2.findContours((old[..., 3] > 128).astype(np.uint8), cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_NONE)
    dish = cv2.drawContours(np.zeros((size, size), np.uint8), [max(outline, key=cv2.contourArea)], -1, 255, -1)
    inside = cv2.erode(dish, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (rim * 2 + 1,) * 2))
    alpha = np.maximum(old[..., 3], inside)
    inside = cv2.GaussianBlur(inside, (0, 0), rim / 3).astype(float)[..., None] / 255
    rgb = new * inside + old[..., :3] * (1 - inside)
    return Image.fromarray(np.dstack([rgb.clip(0, 255).astype(np.uint8), alpha]))


def main(name, photo):
    old = np.array(Image.open(CUTOUTS / f"{name}.webp").convert("RGBA"))
    ground = Image.new("RGBA", (old.shape[1], old.shape[0]), (58, 58, 58, 255))
    ground.alpha_composite(Image.fromarray(old))
    before = cv2.resize(np.array(ground.convert("RGB")), (N, N), interpolation=cv2.INTER_LANCZOS4)
    now = cv2.resize(np.array(Image.open(photo).convert("RGB")), (N, N), interpolation=cv2.INTER_AREA)
    now = lay_over(now, before)
    if name in DISHES:
        join(now, old, N).save(HERE / f"pictures/{name}.webp", quality=88, method=6)
    join(now, old, old.shape[0]).save(CUTOUTS / f"{name}.webp", quality=88, method=6)


if __name__ == "__main__":
    main(*sys.argv[1:])
