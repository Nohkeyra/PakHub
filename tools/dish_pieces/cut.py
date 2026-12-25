"""Cuts the picture of a dish into the pieces that the app takes apart in 3D (feature/dish3d).

    python3 tools/dish_pieces/cut.py [dish ...]

Reads assets/dishes/cutouts/<dish>.webp (or its sharper copy in pictures/) and the outlines in recipes.py, writes assets/dishes/pieces/<dish>.webp
(all pieces on one sheet) and <dish>.json (where they lie, how thick they are and where they float).
Outlines are measured on the picture enlarged three times (1536 dots wide). Needs numpy, opencv and pillow.
"""
import json
import math
import sys
from pathlib import Path

import cv2
import numpy as np
from PIL import Image

from recipes import DISHES

ASSETS = Path(__file__).resolve().parents[2] / "app/src/main/assets/dishes"
N = 1536
SHEET = 1024
ZOOM = 3  # outlines and working picture, in dots of the original


def disc(size):
    return cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (size, size))


def grow(mask, size):
    return cv2.dilate(mask, disc(size))


def shrink(mask, size):
    return cv2.erode(mask, disc(size))


def smooth(mask, amount):
    return ((cv2.GaussianBlur(mask, (0, 0), amount) > 127) * 255).astype(np.uint8)


def largest(mask):
    _, labels, stats, _ = cv2.connectedComponentsWithStats(mask)
    return ((labels == 1 + np.argmax(stats[1:, 4])) * 255).astype(np.uint8)


class Dish:
    def __init__(self, name, recipe):
        self.name, self.recipe = name, recipe
        # A sharper copy of the same picture, where there is one, makes sharper pieces.
        sharp = Path(__file__).resolve().parent / f"pictures/{name}.webp"
        picture = np.array(Image.open(sharp if sharp.exists() else ASSETS / f"cutouts/{name}.webp").convert("RGBA"))
        if not sharp.exists():
            picture = cv2.resize(picture, (N, N), interpolation=cv2.INTER_LANCZOS4)
        soft = cv2.GaussianBlur(picture[..., :3], (0, 0), 2.2).astype(float)
        self.rgb = np.clip(picture[..., :3] + (0.2 if sharp.exists() else 0.6) * (picture[..., :3] - soft), 0, 255).astype(np.uint8)
        self.alpha = picture[..., 3]
        self.taken = np.zeros((N, N), np.uint8)

    def outline(self, shape):
        mask = np.zeros((N, N), np.uint8)
        if "poly" in shape:
            cv2.fillPoly(mask, [np.array(shape["poly"], np.int32)], 255)
        else:
            x, y, rx, ry, *turn = shape["oval"]
            cv2.ellipse(mask, (x, y), (rx, ry), turn[0] if turn else 0, 0, 360, 255, -1, cv2.LINE_AA)
        return mask

    def follow_edge(self, rough, slack):
        """Moves a rough outline to the real edge in the picture."""
        inner, outer = shrink(rough, slack * 2 + 1), grow(rough, slack + 1)
        x, y, w, h = cv2.boundingRect(outer)
        window = np.s_[max(0, y - 40):y + h + 40, max(0, x - 40):x + w + 40]
        marks = np.full(rough.shape, cv2.GC_BGD, np.uint8)
        marks[outer > 0] = cv2.GC_PR_FGD
        marks[inner > 0] = cv2.GC_FGD
        part = marks[window].copy()
        cv2.grabCut(self.rgb[window][..., ::-1].copy(), part, None, np.zeros((1, 65)), np.zeros((1, 65)), 5, cv2.GC_INIT_WITH_MASK)
        found = np.zeros_like(rough)
        found[window] = np.where((part == 1) | (part == 3), 255, 0)
        return smooth(largest(found), 2)

    def cut(self, shape):
        """One piece: its colours, its outline and the box it fills."""
        rough = self.outline(shape)
        mask = self.follow_edge(rough, shape["edge"]) if shape.get("edge") else smooth(rough, shape.get("round", 4))
        for other in shape.get("behind", []):
            mask[grow(self.outline(other), 9) > 0] = 0
        colours = self.rgb
        self.taken |= mask
        if shape.get("fill"):  # what lies under another piece takes the colour beside it
            whole = np.zeros_like(mask)
            cv2.fillPoly(whole, [cv2.convexHull(cv2.findNonZero(shrink(mask, 5)))], 255)
            colours = self.rgb.copy()
            if shape["fill"] is True:
                x, y, w, h = cv2.boundingRect(grow(whole, 15))
                window = np.s_[y:y + h, x:x + w]
                hidden = (shrink(mask, 13)[window] == 0).astype(np.uint8)  # so only the piece itself lends its colour
                colours[window] = cv2.inpaint(colours[window].copy(), hidden, 9, cv2.INPAINT_TELEA)
            else:
                colours[(whole > 0) & (shrink(mask, 21) == 0)] = shape["fill"]
            mask = whole
        if shape.get("mirror"):  # a round slice: the hidden part is its own other side
            x, y = shape["oval"][:2]
            turned = cv2.warpAffine(self.rgb, cv2.getRotationMatrix2D((x, y), 180, 1), (N, N))
            keep = cv2.GaussianBlur(shrink(self.visible(shape), 9), (0, 0), 4)[..., None] / 255
            colours = (colours * keep + turned * (1 - keep)).astype(np.uint8)
        return self.finish(colours, mask)

    def visible(self, shape):
        mask = self.outline(shape)
        for other in shape["mirror"]:
            mask[grow(self.outline(other), 13) > 0] = 0
        return mask

    @staticmethod
    def finish(colours, mask):
        """Colour runs on past the outline, so no edge shows what lay behind the piece."""
        x, y, w, h = cv2.boundingRect(grow(mask, 7))
        window = np.s_[y:y + h, x:x + w]
        inside = shrink(mask, 11)[window]
        outside = ((inside == 0) & (grow(mask, 13)[window] > 0)).astype(np.uint8)
        spread = cv2.inpaint(colours[window].astype(np.uint8), outside, 5, cv2.INPAINT_TELEA)
        keep = cv2.GaussianBlur(shrink(mask, 7)[window], (0, 0), 2)[..., None] / 255
        blend = colours[window] * keep + spread * (1 - keep)
        edge = cv2.GaussianBlur(shrink(mask, 3), (0, 0), 1.6)[window]
        return np.dstack([blend, edge]).clip(0, 255).astype(np.uint8), [x, y, w, h]

    def weave(self, good, size, patch, seed=3, contrast=1.15, level=50):
        """New ground of [size] dots, woven from small patches of what [good] marks."""
        ys = [(y, x) for y in range(0, N - patch, 6) for x in range(0, N - patch, 6)
              if good[y, x] and good[y + patch - 1, x + patch - 1] and good[y:y + patch, x:x + patch].all()]
        assert ys, f"{self.name}: no clear ground to weave from"
        picture = self.rgb.astype(float)
        fine = picture - cv2.GaussianBlur(picture, (0, 0), patch * 0.3)
        rng = np.random.default_rng(seed)
        step = patch // 3
        total = np.zeros((size, size, 3))
        weight = np.full((size, size, 1), 1e-6)
        window = np.outer(np.hanning(patch), np.hanning(patch))[..., None] ** 0.6 + 1e-4
        for y in range(-patch, size, step):
            for x in range(-patch, size, step):
                a, b = ys[rng.integers(len(ys))]
                piece = np.rot90(fine[a:a + patch, b:b + patch], rng.integers(4))
                # It runs on over the edge to the other side, so the ground can also repeat.
                rows, columns = np.arange(y, y + patch) % size, np.arange(x, x + patch) % size
                total[np.ix_(rows, columns)] += piece * window
                weight[np.ix_(rows, columns)] += window
        return np.clip(np.percentile(picture[good], level, axis=0) + total / weight * contrast * 1.4, 0, 255).astype(np.uint8)

    def gravy(self):
        """The surface in the bowl, without the pieces: a square seen from straight above."""
        cx, cy, rx, ry = self.recipe["vessel"]["rim"]
        ground = np.zeros((N, N), np.uint8)
        gx, gy, grx, gry = self.recipe["vessel"]["gravy"]
        cv2.ellipse(ground, (gx, gy), (grx - 24, gry - 24), 0, 0, 360, 255, -1)
        for hole in self.recipe["vessel"].get("not_gravy", []):
            ground[self.outline(hole) > 0] = 0
        good = (ground > 0) & (grow(self.taken, 19) == 0)
        # Calm and a little brighter than between the pieces, where it lies in their shadow.
        return cv2.GaussianBlur(self.weave(good, 512, self.recipe["vessel"].get("patch", 48), contrast=0.9, level=self.recipe["vessel"].get("level", 68)), (0, 0), 2.6)

    def box_faces(self, faces, size=128):
        """The top and the two sides of a cake or a cube, each made square. Side by side on one strip."""
        square = np.float32([[0, 0], [size, 0], [size, size], [0, size]])
        strip = [cv2.warpPerspective(self.rgb, cv2.getPerspectiveTransform(np.float32(face), square), (size, size)) for face in faces]
        return np.dstack([np.hstack(strip), np.full((size, size * len(strip)), 255, np.uint8)])


def pack(pictures):
    """Puts the pieces on one sheet, the tallest first, with room between them for smaller versions."""
    sheet = np.zeros((SHEET, SHEET, 4), np.uint8)
    places, x, y, row = {}, 4, 4, 0
    for name, picture in sorted(pictures.items(), key=lambda item: -item[1].shape[0]):
        h, w = picture.shape[:2]
        if x + w + 4 > SHEET:
            x, y, row = 4, y + row + 8, 0
        assert y + h + 4 <= SHEET, f"The sheet is full at {name} ({w}x{h})"
        sheet[y:y + h, x:x + w] = picture
        places[name] = [x, y, w, h]
        x, row = x + w + 8, max(row, h)
    return sheet, places


def scaled(picture, factor):
    h, w = picture.shape[:2]
    size = max(4, round(w * factor)), max(4, round(h * factor))
    return cv2.resize(picture, size, interpolation=cv2.INTER_AREA)


def leaf(dish, shape):
    """A banana leaf without the food on it: its own outline, new veins."""
    mask = dish.outline(shape)
    ys, xs = np.mgrid[:N, :N].astype(float)
    along = xs * 0.42 + ys * 0.91
    veins = np.sin(along / 17) + 0.5 * np.sin(along / 6.1)
    middle = np.exp(-(((ys - ys[mask > 0].mean()) - (xs - 750) * 0.18) / 7) ** 2)
    light = 1 + 0.25 * np.sin(xs / 260)
    colours = np.stack([34 + veins * 4 + middle * 45, 78 + veins * 7 + middle * 55, 26 + veins * 4 + middle * 30], -1) * light[..., None]
    return dish.finish(colours.clip(0, 255), mask)


def pool(dish, shape):
    """Sauce on a plate, without the food in it. Its piece comes last, so that only sauce is left to weave from."""
    mask = dish.outline(shape)
    good = (shrink(mask, 15) > 0) & (grow(dish.taken, 9) == 0)
    ground = np.tile(dish.weave(good, 512, shape["patch"], contrast=0.8, level=48), (N // 512, N // 512, 1))
    # Calm like sauce, with the shine of the lamp on its few waves.
    ground = cv2.GaussianBlur(ground, (0, 0), 3.2).astype(float)
    waves = cv2.GaussianBlur(np.random.default_rng(5).normal(size=(N, N)), (0, 0), 26)
    shine = np.clip(waves / waves.std() - 1.5, 0, 1)[..., None] ** 1.5
    return dish.finish(ground * (1 - 0.35 * shine) + np.array([255, 214, 180]) * 0.35 * shine, smooth(mask, 22))


def make(name):
    recipe = DISHES[name]
    dish = Dish(name, recipe)
    pictures, pieces = {}, []
    for index, piece in enumerate(recipe["pieces"]):
        kind = piece["kind"]
        entry = {key: piece[key] for key in ("kind", "thick", "to", "relief", "back", "side", "name", "lift", "turn", "tumbles") if key in piece}
        if kind == "dome":
            x, y, r = piece["at"]
            entry["home"] = [round((x - r) / ZOOM, 1), round((y - r) / ZOOM, 1), round(2 * r / ZOOM, 1), round(2 * r / ZOOM, 1)]
        elif kind == "box":
            if "faces" in piece:
                pictures[f"p{index}"] = scaled(dish.box_faces(piece["faces"]), 0.75)
            entry["sheet"] = f"p{index}" if "faces" in piece else piece["same"]
            x, y = piece["at"]
            entry["size"] = piece["size"]
            entry["home"] = [round(x / ZOOM, 1), round(y / ZOOM, 1), 0, 0]
            if "covers" in piece:
                dish.taken |= dish.outline(piece["covers"])
        else:
            if "same" in piece:
                entry["sheet"] = piece["same"]
                first = next(p for p in pieces if p.get("sheet") == piece["same"])
                w, h = first["home"][2:]
                x, y = piece["at"]
                entry["home"] = [round(x / ZOOM - w / 2, 1), round(y / ZOOM - h / 2, 1), w, h]
            else:
                picture, (x, y, w, h) = {"leaf": leaf, "pool": pool}[kind](dish, piece) if kind in ("leaf", "pool") else dish.cut(piece)
                pictures[f"p{index}"] = scaled(picture, piece.get("detail", 1 / 3 if kind == "leaf" else 2 / 3))
                entry["sheet"] = f"p{index}"
                entry["home"] = [round(v / ZOOM, 1) for v in (x, y, w, h)]
        pieces.append(entry)
    vessel = {"kind": recipe["vessel"]["kind"], "rim": [round(v / ZOOM, 1) for v in recipe["vessel"]["rim"]]}
    if vessel["kind"] == "bowl":
        (_, y, rx, ry), (_, gy, grx, _) = recipe["vessel"]["rim"], recipe["vessel"]["gravy"]
        depth = (gy - y) / (rx * math.sqrt(1 - (ry / rx) ** 2))
        vessel["surface"] = [round(grx / rx, 3), round(depth, 3)]  # half width and depth, against the rim
        pictures["gravy"] = np.dstack([scaled(dish.gravy(), 0.5), np.full((256, 256), 255, np.uint8)])
    sheet, places = pack(pictures)
    if vessel["kind"] == "bowl":
        vessel["gravy"] = places["gravy"]
    for entry in pieces:
        if "sheet" in entry:
            entry["cut"] = places[entry.pop("sheet")]
    folder = ASSETS / "pieces"
    folder.mkdir(exist_ok=True)
    Image.fromarray(sheet).save(folder / f"{name}.webp", quality=84, method=6)
    lines = ",\n    ".join(json.dumps(piece) for piece in pieces)
    (folder / f"{name}.json").write_text(
        f'{{\n  "vessel": {json.dumps(vessel)},\n  "labels": {json.dumps(recipe["labels"])},\n  "pieces": [\n    {lines}\n  ]\n}}\n')
    if "grain" in recipe:  # rice, for every dish with a mound of it
        good = dish.outline(recipe["grain"]) > 0
        grains = dish.weave(good, 256, 72, contrast=1.3).astype(float)
        light = grains.mean(-1, keepdims=True)
        # The lamp of the picture is warm; the one in the app adds its own.
        grains = light + (grains - light) * 0.45 + 238 - np.median(light)
        Image.fromarray(grains.clip(0, 255).astype(np.uint8)).save(folder / "rice.webp", quality=88, method=6)
    size = (folder / f"{name}.webp").stat().st_size // 1024
    print(f"{name}: {len(pieces)} pieces, {size} KB")


if __name__ == "__main__":
    for chosen in sys.argv[1:] or DISHES:
        make(chosen)
