#!/usr/bin/env python3
"""
fitbud 3D Visual Golden-Master Verifier (CLI)
Compara una imagen de referencia contra el render actual del motor 3D sin Blender.
Dependencias: pip install pillow numpy
"""
import argparse
import json
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw

ZONES = {
    "sky":              (0.00, 0.00, 1.00, 0.28),
    "mountains":        (0.00, 0.16, 1.00, 0.48),
    "banks_and_trees":  (0.00, 0.28, 1.00, 0.68),
    "water_reflection": (0.18, 0.48, 0.82, 0.80),
    "foreground_boat":  (0.20, 0.66, 0.80, 1.00),
}


def load_cropped_rgb(path: Path, size=(320, 160), crop_top=0.0, crop_bottom=0.0, crop_left=0.0) -> np.ndarray:
    img = Image.open(path).convert("RGB")
    w, h = img.size
    x0 = int(w * crop_left)
    y0 = int(h * crop_top)
    y1 = int(h * (1.0 - crop_bottom))
    img = img.crop((min(x0, w - 1), y0, w, max(y0 + 1, y1))).resize(size, Image.Resampling.LANCZOS)
    return np.asarray(img, dtype=np.float32) / 255.0


def rgb_to_lab(rgb: np.ndarray) -> np.ndarray:
    lin = np.where(rgb <= 0.04045, rgb / 12.92, ((rgb + 0.055) / 1.055) ** 2.4)
    x = lin[..., 0] * 0.4124564 + lin[..., 1] * 0.3575761 + lin[..., 2] * 0.1804375
    y = lin[..., 0] * 0.2126729 + lin[..., 1] * 0.7151522 + lin[..., 2] * 0.0721750
    z = lin[..., 0] * 0.0193339 + lin[..., 1] * 0.1191920 + lin[..., 2] * 0.9503041
    xyz = np.stack([x / 0.95047, y / 1.00000, z / 1.08883], axis=-1)
    f = np.where(xyz > 0.008856, np.cbrt(np.maximum(xyz, 1e-8)), 7.787 * xyz + 16.0 / 116.0)
    L = 116.0 * f[..., 1] - 16.0
    a = 500.0 * (f[..., 0] - f[..., 1])
    b = 200.0 * (f[..., 1] - f[..., 2])
    return np.stack([L, a, b], axis=-1)


def compute_luma(rgb: np.ndarray) -> np.ndarray:
    return 0.2126 * rgb[..., 0] + 0.7152 * rgb[..., 1] + 0.0722 * rgb[..., 2]


def sobel_edges(luma: np.ndarray, thresh: float = 0.14) -> np.ndarray:
    p = np.pad(luma, 1, mode="edge")
    gx = (p[:-2, 2:] + 2 * p[1:-1, 2:] + p[2:, 2:]) - (p[:-2, :-2] + 2 * p[1:-1, :-2] + p[2:, :-2])
    gy = (p[2:, :-2] + 2 * p[2:, 1:-1] + p[2:, 2:]) - (p[:-2, :-2] + 2 * p[:-2, 1:-1] + p[:-2, 2:])
    return np.sqrt(gx * gx + gy * gy) > thresh


def dilate_mask(mask: np.ndarray, radius: int = 2) -> np.ndarray:
    out = mask.copy()
    for dy in range(-radius, radius + 1):
        for dx in range(-radius, radius + 1):
            if dx == 0 and dy == 0:
                continue
            out |= np.roll(np.roll(mask, dy, axis=0), dx, axis=1)
    return out


def compute_ssim(a: np.ndarray, b: np.ndarray, block: int = 8) -> float:
    h, w = a.shape
    c1, c2 = 0.01 ** 2, 0.03 ** 2
    vals = []
    for y in range(0, h - block + 1, block):
        for x in range(0, w - block + 1, block):
            pa = a[y:y + block, x:x + block]
            pb = b[y:y + block, x:x + block]
            ma, mb = pa.mean(), pb.mean()
            va, vb = pa.var(), pb.var()
            cov = ((pa - ma) * (pb - mb)).mean()
            s = ((2 * ma * mb + c1) * (2 * cov + c2)) / ((ma ** 2 + mb ** 2 + c1) * (va + vb + c2))
            vals.append(s)
    return float(np.clip(np.mean(vals), 0.0, 1.0)) if vals else 0.0


def water_reflection_corr(luma: np.ndarray) -> float:
    h, w = luma.shape
    x0, x1 = int(w * 0.22), int(w * 0.78)
    upper = luma[int(h * 0.22):int(h * 0.48), x0:x1]
    lower = luma[int(h * 0.48):int(h * 0.74), x0:x1]
    mh = min(upper.shape[0], lower.shape[0])
    upper_flip = np.flipud(upper[-mh:, :]).flatten()
    lower_flat = lower[:mh, :].flatten()
    if upper_flip.std() < 1e-5 or lower_flat.std() < 1e-5:
        return 0.0
    corr = float(np.corrcoef(upper_flip, lower_flat)[0, 1])
    return max(0.0, corr)


def save_diff_overlay(ref_rgb: np.ndarray, act_rgb: np.ndarray, de_map: np.ndarray,
                      e_ref: np.ndarray, e_act: np.ndarray, out_path: Path) -> None:
    h, w, _ = ref_rgb.shape
    norm_de = np.clip(de_map / 35.0, 0.0, 1.0)
    heat = np.zeros_like(ref_rgb)
    heat[..., 0] = np.clip(norm_de * 1.6, 0.0, 1.0)
    heat[..., 1] = np.clip(1.0 - np.abs(norm_de - 0.35) * 1.8, 0.0, 1.0) * 0.75
    heat[..., 2] = np.clip(1.0 - norm_de * 1.7, 0.0, 1.0) * 0.65

    edge_vis = (act_rgb * 0.35).copy()
    both = e_ref & dilate_mask(e_act, 1)
    edge_vis[e_ref] = [0.06, 0.75, 0.78]
    edge_vis[e_act] = [0.95, 0.31, 0.12]
    edge_vis[both] = [0.98, 0.98, 0.98]

    stacked = np.concatenate([ref_rgb, act_rgb, heat, edge_vis], axis=1)
    img = Image.fromarray((np.clip(stacked, 0, 1) * 255).astype(np.uint8))
    draw = ImageDraw.Draw(img)
    for idx, label in enumerate(["REF", "ACTUAL", "DELTA-E HEATMAP", "EDGES (REF=CYAN / ACT=ORANGE)"]):
        draw.rectangle([idx * w + 4, 4, idx * w + 190, 18], fill=(18, 35, 32))
        draw.text((idx * w + 8, 6), label, fill=(200, 250, 43))
    out_path.parent.mkdir(parents=True, exist_ok=True)
    img.save(out_path)


def verify(ref_path: Path, act_path: Path, threshold: float, crop_top: float, crop_bottom: float,
           crop_left: float, out_json: Path, out_diff: Path) -> int:
    ref = load_cropped_rgb(ref_path, crop_top=crop_top, crop_bottom=crop_bottom, crop_left=crop_left)
    act = load_cropped_rgb(act_path, crop_top=crop_top, crop_bottom=crop_bottom, crop_left=crop_left)

    lab_ref, lab_act = rgb_to_lab(ref), rgb_to_lab(act)
    de_map = np.linalg.norm(lab_ref - lab_act, axis=-1)
    luma_ref, luma_act = compute_luma(ref), compute_luma(act)
    e_ref, e_act = sobel_edges(luma_ref), sobel_edges(luma_act)

    h, w = luma_ref.shape
    zone_results = {}
    action_items = []

    for name, (x0f, y0f, x1f, y1f) in ZONES.items():
        x0, x1 = int(w * x0f), int(w * x1f)
        y0, y1 = int(h * y0f), int(h * y1f)

        z_de = float(de_map[y0:y1, x0:x1].mean())
        z_ssim = compute_ssim(luma_ref[y0:y1, x0:x1], luma_act[y0:y1, x0:x1])

        er = e_ref[y0:y1, x0:x1]
        ea = e_act[y0:y1, x0:x1]
        denom = int(er.sum() + ea.sum())
        if denom > 0:
            edge_score = float(((er & dilate_mask(ea, 2)).sum() + (ea & dilate_mask(er, 2)).sum()) / denom)
        else:
            edge_score = 1.0

        de_score = float(np.clip(1.0 - z_de / 38.0, 0.0, 1.0))
        z_total = round((0.35 * z_ssim + 0.35 * de_score + 0.30 * edge_score) * 100.0, 1)

        dL = float((lab_act[y0:y1, x0:x1, 0] - lab_ref[y0:y1, x0:x1, 0]).mean())
        dA = float((lab_act[y0:y1, x0:x1, 1] - lab_ref[y0:y1, x0:x1, 1]).mean())
        dB = float((lab_act[y0:y1, x0:x1, 2] - lab_ref[y0:y1, x0:x1, 2]).mean())

        zone_results[name] = {
            "score": z_total,
            "ssim": round(z_ssim, 3),
            "delta_e": round(z_de, 2),
            "edge_overlap": round(edge_score, 3),
            "bias_lab": {"dL": round(dL, 1), "dA": round(dA, 1), "dB": round(dB, 1)},
            "status": "PASS" if z_total >= 72.0 else "FAIL"
        }

        if z_de > 12.0:
            tone = "demasiado oscuro" if dL < -4 else ("demasiado claro" if dL > 4 else "desviación cromática")
            temp = "demasiado frío" if dB < -4 else ("demasiado cálido" if dB > 4 else "")
            action_items.append(
                f"[{name}] Color/Luz fuera de rango (ΔE={z_de:.1f}, {tone} {temp}). Ajustar albedo/niebla/luz solar."
            )
        if edge_score < 0.58:
            action_items.append(
                f"[{name}] Desalineación de siluetas/geometría (EdgeOverlap={edge_score:.2f}). Revisar posición/escala/FOV."
            )

    ref_refl = water_reflection_corr(luma_ref)
    act_refl = water_reflection_corr(luma_act)
    refl_score = float(np.clip(1.0 - abs(ref_refl - act_refl) / max(0.35, ref_refl), 0.0, 1.0))
    if ref_refl > 0.25 and act_refl < ref_refl * 0.65:
        action_items.append(
            f"[water_reflection] Reflejo planar débil o ausente (ref={ref_refl:.2f}, actual={act_refl:.2f})."
        )

    global_ssim = compute_ssim(luma_ref, luma_act)
    global_de = float(de_map.mean())
    global_de_score = float(np.clip(1.0 - global_de / 38.0, 0.0, 1.0))
    global_edge = float(np.mean([z["edge_overlap"] for z in zone_results.values()]))

    final_score = round((0.30 * global_ssim + 0.30 * global_de_score + 0.25 * global_edge + 0.15 * refl_score) * 100.0, 1)
    all_zones_ok = all(z["score"] >= 70.0 for z in zone_results.values())
    passed = (final_score >= threshold) and all_zones_ok

    report = {
        "passed": passed,
        "global_score": final_score,
        "threshold": threshold,
        "metrics": {
            "ssim": round(global_ssim, 3),
            "mean_delta_e": round(global_de, 2),
            "edge_overlap": round(global_edge, 3),
            "water_reflection_ref": round(ref_refl, 3),
            "water_reflection_actual": round(act_refl, 3),
            "water_reflection_score": round(refl_score * 100.0, 1),
        },
        "zones": zone_results,
        "action_items": action_items,
    }

    out_json.parent.mkdir(parents=True, exist_ok=True)
    out_json.write_text(json.dumps(report, indent=2, ensure_ascii=False), encoding="utf-8")
    save_diff_overlay(ref, act, de_map, e_ref, e_act, out_diff)
    print(json.dumps(report, indent=2, ensure_ascii=False))
    return 0 if passed else 1


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="fitbud 3D Visual Scene Verifier")
    parser.add_argument("--ref", type=Path, required=True, help="Imagen de referencia objetivo")
    parser.add_argument("--actual", type=Path, required=True, help="Render generado por el motor 3D")
    parser.add_argument("--threshold", type=float, default=82.0, help="Puntuación mínima (0-100)")
    parser.add_argument("--crop-top", type=float, default=0.15, help="Franja superior a ignorar (HUD)")
    parser.add_argument("--crop-bottom", type=float, default=0.275, help="Franja inferior a ignorar (HUD)")
    parser.add_argument("--crop-left", type=float, default=0.0, help="Franja izquierda a ignorar (island)")
    parser.add_argument("--out-json", type=Path, default=Path("visual_report.json"))
    parser.add_argument("--out-diff", type=Path, default=Path("visual_diff.png"))
    args = parser.parse_args()
    sys.exit(
        verify(
            args.ref,
            args.actual,
            args.threshold,
            args.crop_top,
            args.crop_bottom,
            args.crop_left,
            args.out_json,
            args.out_diff,
        )
    )
