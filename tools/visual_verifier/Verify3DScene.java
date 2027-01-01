import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

/**
 * Pure-JDK fallback oracle matching tools/verify_3d_scene.py (SSIM 8x8, CIE dE76,
 * tolerant Sobel Edge IoU r=2, water planar reflection correlation, and 4-panel diff PNG).
 */
public class Verify3DScene {
    static final int W = 320;
    static final int H = 160;
    static final String[] ZONE_NAMES = {"sky", "mountains", "banks_and_trees", "water_reflection", "foreground_boat"};
    static final double[][] ZONE_BOXES = {
        {0.00, 0.00, 1.00, 0.28},
        {0.00, 0.16, 1.00, 0.48},
        {0.00, 0.28, 1.00, 0.68},
        {0.18, 0.48, 0.82, 0.80},
        {0.20, 0.66, 0.80, 1.00},
    };

    static double[][][] loadCroppedRgb(File f, double cropTop, double cropBottom, double cropLeft) throws Exception {
        BufferedImage src = ImageIO.read(f);
        if (src == null) {
            throw new IllegalArgumentException("Failed to decode image: " + f.getAbsolutePath());
        }
        int sw = src.getWidth();
        int sh = src.getHeight();
        int x0 = Math.min(sw - 1, Math.max(0, (int) (sw * cropLeft)));
        int y0 = Math.min(sh - 1, Math.max(0, (int) (sh * cropTop)));
        int y1 = Math.max(y0 + 1, Math.min(sh, (int) (sh * (1.0 - cropBottom))));
        BufferedImage sub = src.getSubimage(x0, y0, sw - x0, y1 - y0);
        BufferedImage scaled = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(sub, 0, 0, W, H, null);
        g.dispose();
        double[][][] rgb = new double[H][W][3];
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int p = scaled.getRGB(x, y);
                rgb[y][x][0] = ((p >> 16) & 255) / 255.0;
                rgb[y][x][1] = ((p >> 8) & 255) / 255.0;
                rgb[y][x][2] = (p & 255) / 255.0;
            }
        }
        return rgb;
    }

    static double[][][] rgbToLab(double[][][] rgb) {
        double[][][] lab = new double[H][W][3];
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                double r = rgb[y][x][0];
                double g = rgb[y][x][1];
                double b = rgb[y][x][2];
                r = (r <= 0.04045) ? r / 12.92 : Math.pow((r + 0.055) / 1.055, 2.4);
                g = (g <= 0.04045) ? g / 12.92 : Math.pow((g + 0.055) / 1.055, 2.4);
                b = (b <= 0.04045) ? b / 12.92 : Math.pow((b + 0.055) / 1.055, 2.4);
                double X = (r * 0.4124564 + g * 0.3575761 + b * 0.1804375) / 0.95047;
                double Y = (r * 0.2126729 + g * 0.7151522 + b * 0.0721750) / 1.00000;
                double Z = (r * 0.0193339 + g * 0.1191920 + b * 0.9503041) / 1.08883;
                double fx = (X > 0.008856) ? Math.cbrt(Math.max(X, 1e-8)) : 7.787 * X + 16.0 / 116.0;
                double fy = (Y > 0.008856) ? Math.cbrt(Math.max(Y, 1e-8)) : 7.787 * Y + 16.0 / 116.0;
                double fz = (Z > 0.008856) ? Math.cbrt(Math.max(Z, 1e-8)) : 7.787 * Z + 16.0 / 116.0;
                lab[y][x][0] = 116.0 * fy - 16.0;
                lab[y][x][1] = 500.0 * (fx - fy);
                lab[y][x][2] = 200.0 * (fy - fz);
            }
        }
        return lab;
    }

    static double[][] computeLuma(double[][][] rgb) {
        double[][] l = new double[H][W];
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                l[y][x] = 0.2126 * rgb[y][x][0] + 0.7152 * rgb[y][x][1] + 0.0722 * rgb[y][x][2];
            }
        }
        return l;
    }

    static boolean[][] sobelEdges(double[][] luma, double thresh) {
        boolean[][] e = new boolean[H][W];
        for (int y = 0; y < H; y++) {
            int ym = Math.max(0, y - 1);
            int yp = Math.min(H - 1, y + 1);
            for (int x = 0; x < W; x++) {
                int xm = Math.max(0, x - 1);
                int xp = Math.min(W - 1, x + 1);
                double gx = (luma[ym][xp] + 2 * luma[y][xp] + luma[yp][xp])
                    - (luma[ym][xm] + 2 * luma[y][xm] + luma[yp][xm]);
                double gy = (luma[yp][xm] + 2 * luma[yp][x] + luma[yp][xp])
                    - (luma[ym][xm] + 2 * luma[ym][x] + luma[ym][xp]);
                e[y][x] = Math.hypot(gx, gy) > thresh;
            }
        }
        return e;
    }

    static boolean[][] dilate(boolean[][] m, int y0, int y1, int x0, int x1, int r) {
        int mh = y1 - y0;
        int mw = x1 - x0;
        boolean[][] out = new boolean[mh][mw];
        for (int y = 0; y < mh; y++) {
            for (int x = 0; x < mw; x++) {
                boolean hit = false;
                for (int dy = -r; dy <= r && !hit; dy++) {
                    int ny = Math.floorMod(y + dy, mh);
                    for (int dx = -r; dx <= r && !hit; dx++) {
                        int nx = Math.floorMod(x + dx, mw);
                        if (m[y0 + ny][x0 + nx]) hit = true;
                    }
                }
                out[y][x] = hit;
            }
        }
        return out;
    }

    static double computeSsim(double[][] a, double[][] b, int y0, int y1, int x0, int x1) {
        double c1 = 0.01 * 0.01;
        double c2 = 0.03 * 0.03;
        int block = 8;
        double sum = 0;
        int cnt = 0;
        for (int y = y0; y <= y1 - block; y += block) {
            for (int x = x0; x <= x1 - block; x += block) {
                double ma = 0;
                double mb = 0;
                for (int dy = 0; dy < block; dy++) {
                    for (int dx = 0; dx < block; dx++) {
                        ma += a[y + dy][x + dx];
                        mb += b[y + dy][x + dx];
                    }
                }
                ma /= 64.0;
                mb /= 64.0;
                double va = 0;
                double vb = 0;
                double cov = 0;
                for (int dy = 0; dy < block; dy++) {
                    for (int dx = 0; dx < block; dx++) {
                        double da = a[y + dy][x + dx] - ma;
                        double db = b[y + dy][x + dx] - mb;
                        va += da * da;
                        vb += db * db;
                        cov += da * db;
                    }
                }
                va /= 64.0;
                vb /= 64.0;
                cov /= 64.0;
                sum += ((2 * ma * mb + c1) * (2 * cov + c2)) / ((ma * ma + mb * mb + c1) * (va + vb + c2));
                cnt++;
            }
        }
        return cnt == 0 ? 0.0 : Math.max(0.0, Math.min(1.0, sum / cnt));
    }

    static double waterReflCorr(double[][] luma) {
        int x0 = (int) (W * 0.22);
        int x1 = (int) (W * 0.78);
        int uy0 = (int) (H * 0.22);
        int uy1 = (int) (H * 0.48);
        int ly0 = (int) (H * 0.48);
        int ly1 = (int) (H * 0.74);
        int mh = Math.min(uy1 - uy0, ly1 - ly0);
        int mw = x1 - x0;
        int n = mh * mw;
        double[] u = new double[n];
        double[] l = new double[n];
        double mu = 0;
        double ml = 0;
        int k = 0;
        for (int dy = 0; dy < mh; dy++) {
            int uy = uy1 - 1 - dy;
            int ly = ly0 + dy;
            for (int x = x0; x < x1; x++) {
                u[k] = luma[uy][x];
                l[k] = luma[ly][x];
                mu += u[k];
                ml += l[k];
                k++;
            }
        }
        mu /= n;
        ml /= n;
        double vu = 0;
        double vl = 0;
        double cov = 0;
        for (int i = 0; i < n; i++) {
            double du = u[i] - mu;
            double dl = l[i] - ml;
            vu += du * du;
            vl += dl * dl;
            cov += du * dl;
        }
        double su = Math.sqrt(vu / n);
        double sl = Math.sqrt(vl / n);
        if (su < 1e-5 || sl < 1e-5) return 0.0;
        return Math.max(0.0, (cov / n) / (su * sl));
    }

    static int clampByte(double v) {
        return Math.max(0, Math.min(255, (int) Math.round(v * 255.0)));
    }

    static void saveDiffOverlay(
        double[][][] ref,
        double[][][] act,
        double[][] deMap,
        boolean[][] eRef,
        boolean[][] eAct,
        File out
    ) throws Exception {
        BufferedImage img = new BufferedImage(W * 4, H, BufferedImage.TYPE_INT_RGB);
        boolean[][] dAct = dilate(eAct, 0, H, 0, W, 1);
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                img.setRGB(x, y, (clampByte(ref[y][x][0]) << 16) | (clampByte(ref[y][x][1]) << 8) | clampByte(ref[y][x][2]));
                img.setRGB(W + x, y, (clampByte(act[y][x][0]) << 16) | (clampByte(act[y][x][1]) << 8) | clampByte(act[y][x][2]));
                double nd = Math.max(0.0, Math.min(1.0, deMap[y][x] / 35.0));
                double hr = Math.max(0.0, Math.min(1.0, nd * 1.6));
                double hg = Math.max(0.0, Math.min(1.0, 1.0 - Math.abs(nd - 0.35) * 1.8)) * 0.75;
                double hb = Math.max(0.0, Math.min(1.0, 1.0 - nd * 1.7)) * 0.65;
                img.setRGB(2 * W + x, y, (clampByte(hr) << 16) | (clampByte(hg) << 8) | clampByte(hb));

                double er = act[y][x][0] * 0.35;
                double eg = act[y][x][1] * 0.35;
                double eb = act[y][x][2] * 0.35;
                if (eRef[y][x]) { er = 0.06; eg = 0.75; eb = 0.78; }
                if (eAct[y][x]) { er = 0.95; eg = 0.31; eb = 0.12; }
                if (eRef[y][x] && dAct[y][x]) { er = 0.98; eg = 0.98; eb = 0.98; }
                img.setRGB(3 * W + x, y, (clampByte(er) << 16) | (clampByte(eg) << 8) | clampByte(eb));
            }
        }
        Graphics2D g = img.createGraphics();
        g.setFont(new Font("SansSerif", Font.BOLD, 10));
        String[] labels = {"REF", "ACTUAL", "DELTA-E HEATMAP", "EDGES (REF=CYAN / ACT=ORANGE)"};
        for (int i = 0; i < 4; i++) {
            g.setColor(new Color(18, 35, 32));
            g.fillRect(i * W + 4, 4, 195, 16);
            g.setColor(new Color(200, 250, 43));
            g.drawString(labels[i], i * W + 8, 15);
        }
        g.dispose();
        File parent = out.getParentFile();
        if (parent != null) parent.mkdirs();
        ImageIO.write(img, "png", out);
    }

    public static void main(String[] args) throws Exception {
        File refFile = new File(args[0]);
        File actFile = new File(args[1]);
        double threshold = Double.parseDouble(args[2]);
        double cropTop = Double.parseDouble(args[3]);
        double cropBottom = Double.parseDouble(args[4]);
        double cropLeft = Double.parseDouble(args[5]);
        File outJson = new File(args[6]);
        File outDiff = new File(args[7]);

        double[][][] ref = loadCroppedRgb(refFile, cropTop, cropBottom, cropLeft);
        double[][][] act = loadCroppedRgb(actFile, cropTop, cropBottom, cropLeft);
        double[][][] labRef = rgbToLab(ref);
        double[][][] labAct = rgbToLab(act);
        double[][] deMap = new double[H][W];
        double deSum = 0;
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                double dl = labRef[y][x][0] - labAct[y][x][0];
                double da = labRef[y][x][1] - labAct[y][x][1];
                double db = labRef[y][x][2] - labAct[y][x][2];
                deMap[y][x] = Math.sqrt(dl * dl + da * da + db * db);
                deSum += deMap[y][x];
            }
        }
        double[][] lRef = computeLuma(ref);
        double[][] lAct = computeLuma(act);
        boolean[][] eRef = sobelEdges(lRef, 0.14);
        boolean[][] eAct = sobelEdges(lAct, 0.14);

        double edgeSum = 0;
        boolean allZonesOk = true;
        java.util.List<String> actions = new ArrayList<>();
        StringBuilder zJson = new StringBuilder();

        for (int zi = 0; zi < ZONE_NAMES.length; zi++) {
            String name = ZONE_NAMES[zi];
            double[] bx = ZONE_BOXES[zi];
            int x0 = (int) (W * bx[0]);
            int x1 = (int) (W * bx[2]);
            int y0 = (int) (H * bx[1]);
            int y1 = (int) (H * bx[3]);
            int zCnt = (y1 - y0) * (x1 - x0);
            double zDe = 0, dL = 0, dA = 0, dB = 0;
            double refR = 0, refG = 0, refB = 0, actR = 0, actG = 0, actB = 0;
            for (int y = y0; y < y1; y++) {
                for (int x = x0; x < x1; x++) {
                    zDe += deMap[y][x];
                    dL += labAct[y][x][0] - labRef[y][x][0];
                    dA += labAct[y][x][1] - labRef[y][x][1];
                    dB += labAct[y][x][2] - labRef[y][x][2];
                    refR += ref[y][x][0]; refG += ref[y][x][1]; refB += ref[y][x][2];
                    actR += act[y][x][0]; actG += act[y][x][1]; actB += act[y][x][2];
                }
            }
            zDe /= zCnt; dL /= zCnt; dA /= zCnt; dB /= zCnt;
            double zSsim = computeSsim(lRef, lAct, y0, y1, x0, x1);
            boolean[][] dEa = dilate(eAct, y0, y1, x0, x1, 2);
            boolean[][] dEr = dilate(eRef, y0, y1, x0, x1, 2);
            int erSum = 0, eaSum = 0, hitR = 0, hitA = 0;
            for (int y = y0; y < y1; y++) {
                for (int x = x0; x < x1; x++) {
                    if (eRef[y][x]) { erSum++; if (dEa[y - y0][x - x0]) hitR++; }
                    if (eAct[y][x]) { eaSum++; if (dEr[y - y0][x - x0]) hitA++; }
                }
            }
            double edgeScore = (erSum + eaSum > 0) ? (double) (hitR + hitA) / (erSum + eaSum) : 1.0;
            edgeSum += edgeScore;
            double deScore = Math.max(0.0, Math.min(1.0, 1.0 - zDe / 38.0));
            double zTotal = Math.round((0.35 * zSsim + 0.35 * deScore + 0.30 * edgeScore) * 1000.0) / 10.0;
            if (zTotal < 70.0) allZonesOk = false;

            if (zDe > 12.0) {
                String tone = dL < -4 ? "demasiado oscuro" : (dL > 4 ? "demasiado claro" : "desviación cromática");
                String temp = dB < -4 ? "demasiado frío" : (dB > 4 ? "demasiado cálido" : "");
                actions.add(String.format(Locale.US, "[%s] Color/Luz fuera de rango (ΔE=%.1f, %s %s).", name, zDe, tone, temp));
            }
            if (edgeScore < 0.58) {
                actions.add(String.format(Locale.US, "[%s] Desalineación de siluetas (EdgeOverlap=%.2f).", name, edgeScore));
            }
            if (zi > 0) zJson.append(",\n");
            zJson.append(String.format(Locale.US,
                "    \"%s\": { \"score\": %.1f, \"ssim\": %.3f, \"delta_e\": %.2f, \"edge_overlap\": %.3f, " +
                "\"bias_lab\": {\"dL\": %.1f, \"dA\": %.1f, \"dB\": %.1f}, " +
                "\"mean_rgb_ref\": [%.2f, %.2f, %.2f], \"mean_rgb_act\": [%.2f, %.2f, %.2f], \"status\": \"%s\" }",
                name, zTotal, zSsim, zDe, edgeScore, dL, dA, dB,
                refR / zCnt, refG / zCnt, refB / zCnt, actR / zCnt, actG / zCnt, actB / zCnt,
                zTotal >= 72.0 ? "PASS" : "FAIL"));
        }

        double refRefl = waterReflCorr(lRef);
        double actRefl = waterReflCorr(lAct);
        double reflScore = Math.max(0.0, Math.min(1.0, 1.0 - Math.abs(refRefl - actRefl) / Math.max(0.35, refRefl)));
        if (refRefl > 0.25 && actRefl < refRefl * 0.65) {
            actions.add(String.format(Locale.US, "[water_reflection] Reflejo débil (ref=%.2f, actual=%.2f).", refRefl, actRefl));
        }

        double gSsim = computeSsim(lRef, lAct, 0, H, 0, W);
        double gDe = deSum / (W * H);
        double gDeScore = Math.max(0.0, Math.min(1.0, 1.0 - gDe / 38.0));
        double gEdge = edgeSum / ZONE_NAMES.length;
        double finalScore = Math.round((0.30 * gSsim + 0.30 * gDeScore + 0.25 * gEdge + 0.15 * reflScore) * 1000.0) / 10.0;
        boolean passed = (finalScore >= threshold) && allZonesOk;

        StringBuilder actJson = new StringBuilder();
        for (int i = 0; i < actions.size(); i++) {
            if (i > 0) actJson.append(",\n");
            actJson.append("    \"").append(actions.get(i).replace("\"", "\\\"")).append("\"");
        }

        String report = String.format(Locale.US,
            "{\n  \"passed\": %s,\n  \"global_score\": %.1f,\n  \"threshold\": %.1f,\n" +
            "  \"metrics\": {\n    \"ssim\": %.3f,\n    \"mean_delta_e\": %.2f,\n    \"edge_overlap\": %.3f,\n" +
            "    \"water_reflection_ref\": %.3f,\n    \"water_reflection_actual\": %.3f,\n    \"water_reflection_score\": %.1f\n  },\n" +
            "  \"zones\": {\n%s\n  },\n  \"action_items\": [\n%s\n  ]\n}\n",
            passed, finalScore, threshold, gSsim, gDe, gEdge, refRefl, actRefl, reflScore * 100.0, zJson, actJson);

        File jsonParent = outJson.getParentFile();
        if (jsonParent != null) jsonParent.mkdirs();
        Files.writeString(outJson.toPath(), report, StandardCharsets.UTF_8);
        saveDiffOverlay(ref, act, deMap, eRef, eAct, outDiff);
        System.out.println(report);
        System.exit(passed ? 0 : 1);
    }
}
