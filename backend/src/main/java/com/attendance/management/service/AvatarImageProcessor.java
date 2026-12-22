package com.attendance.management.service;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Iterator;

/**
 * Normalises raw KYC employee photos for circular avatars.
 *
 * <p>Uses a dependency-free skin-region detector to locate the face, corrects
 * sideways phone uploads, then crops a square head-and-shoulders image and
 * re-encodes it as a compact JPEG. Falls back to null when the source cannot
 * be decoded so callers can serve the original image instead.</p>
 */
final class AvatarImageProcessor {

    private static final int ANALYSIS_MAX_DIMENSION = 256;
    private static final int OUTPUT_SIZE = 256;
    private static final float JPEG_QUALITY = 0.86f;

    private AvatarImageProcessor() {
    }

    static byte[] processJpeg(byte[] original) {
        if (original == null || original.length == 0) {
            return null;
        }
        try {
            BufferedImage source = ImageIO.read(new ByteArrayInputStream(original));
            if (source == null || source.getWidth() < 2 || source.getHeight() < 2) {
                return null;
            }
            int origW = source.getWidth();
            int origH = source.getHeight();
            BufferedImage analysis = scaleForAnalysis(source);
            Detection detection = detectFace(analysis);
            if (detection == null) {
                return null;
            }
            int w = analysis.getWidth();
            int h = analysis.getHeight();
            double fx = (double) origW / w;
            double fy = (double) origH / h;
            int rotation = detection.rotation(); // 0, 90 (CW), or -90 (CCW)
            int rw;
            int rh;
            double rx0;
            double ry0;
            double rbw;
            double rbh;
            if (rotation == 0) {
                rw = origW;
                rh = origH;
                rx0 = detection.minX() * fx;
                ry0 = detection.minY() * fy;
                rbw = detection.width() * fx;
                rbh = detection.height() * fy;
            } else if (rotation == 90) {
                rw = origH;
                rh = origW;
                rx0 = origH - (detection.minY() + detection.height()) * fy;
                ry0 = detection.minX() * fx;
                rbw = detection.height() * fy;
                rbh = detection.width() * fx;
            } else {
                rw = origH;
                rh = origW;
                rx0 = detection.minY() * fy;
                ry0 = origW - (detection.minX() + detection.width()) * fx;
                rbw = detection.height() * fy;
                rbh = detection.width() * fx;
            }

            double side = Math.max(rbw * 1.58, rbh * 1.2);
            double centerX = rx0 + rbw * 0.5;
            double centerY = ry0 + rbh * 0.37;
            int size = (int) Math.round(side);
            size = Math.max(1, Math.min(size, Math.min(rw, rh)));
            int left = clamp((int) Math.round(centerX - size / 2.0), 0, rw - size);
            int top = clamp((int) Math.round(centerY - size / 2.0), 0, rh - size);

            BufferedImage oriented = rotation == 0 ? source : rotateQuarter(source, rotation);
            BufferedImage square = oriented.getSubimage(left, top, size, size);
            BufferedImage output = new BufferedImage(OUTPUT_SIZE, OUTPUT_SIZE, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = output.createGraphics();
            try {
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                graphics.setRenderingHint(RenderingHints.KEY_RENDERING,
                        RenderingHints.VALUE_RENDER_QUALITY);
                graphics.drawImage(square, 0, 0, OUTPUT_SIZE, OUTPUT_SIZE, null);
            } finally {
                graphics.dispose();
            }
            return encodeJpeg(output);
        } catch (Exception ex) {
            return null;
        }
    }

    private static BufferedImage scaleForAnalysis(BufferedImage source) {
        int origW = source.getWidth();
        int origH = source.getHeight();
        double scale = Math.min(1.0, (double) ANALYSIS_MAX_DIMENSION / Math.max(origW, origH));
        int w = Math.max(1, (int) Math.round(origW * scale));
        int h = Math.max(1, (int) Math.round(origH * scale));
        BufferedImage analysis = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = analysis.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(source, 0, 0, w, h, null);
        } finally {
            graphics.dispose();
        }
        return analysis;
    }

    private static Detection detectFace(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        int[] rgb = image.getRGB(0, 0, w, h, null, 0, w);
        int[] r = new int[w * h];
        int[] g = new int[w * h];
        int[] b = new int[w * h];
        byte[] skin = new byte[w * h];
        for (int i = 0; i < rgb.length; i++) {
            int value = rgb[i];
            int red = (value >> 16) & 0xff;
            int green = (value >> 8) & 0xff;
            int blue = value & 0xff;
            r[i] = red;
            g[i] = green;
            b[i] = blue;
            double cb = 128 - 0.168736 * red - 0.331264 * green + 0.5 * blue;
            double cr = 128 + 0.5 * red - 0.418688 * green - 0.081312 * blue;
            int max = Math.max(red, Math.max(green, blue));
            int min = Math.min(red, Math.min(green, blue));
            if (red > 55 && green > 25 && blue > 10
                    && cr >= 133 && cr <= 178 && cb >= 72 && cb <= 130
                    && (red - green) > 8 && (red - blue) > 12
                    && max < 252 && min < 235) {
                skin[i] = 1;
            }
        }
        // Dilate by one pixel to bridge eyes, mouth and other non-skin facial features.
        byte[] mask = new byte[w * h];
        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                if (skin[y * w + x] == 0) {
                    continue;
                }
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        mask[(y + dy) * w + (x + dx)] = 1;
                    }
                }
            }
        }

        byte[] visited = new byte[w * h];
        int[] stack = new int[w * h];
        int total = w * h;
        Detection best = null;
        double bestScore = -1;
        for (int start = 0; start < mask.length; start++) {
            if (mask[start] == 0 || visited[start] != 0) {
                continue;
            }
            int top = 0;
            stack[top++] = start;
            visited[start] = 1;
            int area = 0;
            int minX = w;
            int maxX = 0;
            int minY = h;
            int maxY = 0;
            long sumX = 0;
            long sumY = 0;
            while (top > 0) {
                int p = stack[--top];
                int x = p % w;
                int y = p / w;
                area++;
                if (x < minX) minX = x;
                if (x > maxX) maxX = x;
                if (y < minY) minY = y;
                if (y > maxY) maxY = y;
                sumX += x;
                sumY += y;
                if (x > 0 && mask[p - 1] != 0 && visited[p - 1] == 0) {
                    visited[p - 1] = 1;
                    stack[top++] = p - 1;
                }
                if (x < w - 1 && mask[p + 1] != 0 && visited[p + 1] == 0) {
                    visited[p + 1] = 1;
                    stack[top++] = p + 1;
                }
                if (y > 0 && mask[p - w] != 0 && visited[p - w] == 0) {
                    visited[p - w] = 1;
                    stack[top++] = p - w;
                }
                if (y < h - 1 && mask[p + w] != 0 && visited[p + w] == 0) {
                    visited[p + w] = 1;
                    stack[top++] = p + w;
                }
            }
            if (area < total * 0.004 || area > total * 0.55) {
                continue;
            }
            double cx = (double) sumX / area;
            double cy = (double) sumY / area;
            int bw = maxX - minX + 1;
            int bh = maxY - minY + 1;
            double cxNorm = cx / w - 0.5;
            double cyNorm = cy / h - 0.5;
            double centerPenalty = Math.sqrt(cxNorm * cxNorm * 1.2 + cyNorm * cyNorm * 0.8);
            double aspect = (double) bw / bh;
            if (aspect > 2.8 || aspect < 0.4) {
                continue;
            }
            double score = area * (1 - Math.min(1.1, centerPenalty * 1.4));
            if (score > bestScore) {
                bestScore = score;
                best = new Detection(minX, minY, bw, bh, cx, cy);
            }
        }
        if (best == null) {
            return null;
        }

        int rotation = 0;
        if (best.width() > best.height() * 1.16) {
            // A sideways face: hair is the dark strip beside one end of the skin blob.
            int thickness = Math.max(5, (int) Math.round(best.width() * 0.14));
            double left = stripLuminance(r, g, b, w, h,
                    Math.max(0, best.minX() - thickness), Math.max(0, best.minX()),
                    Math.max(0, best.minY()), Math.min(h - 1, best.minY() + best.height()));
            double right = stripLuminance(r, g, b, w, h,
                    Math.min(w, best.minX() + best.width()), Math.min(w, best.minX() + best.width() + thickness),
                    Math.max(0, best.minY()), Math.min(h - 1, best.minY() + best.height()));
            rotation = left < right ? 90 : -90;
        }
        return new Detection(best.minX(), best.minY(), best.width(), best.height(),
                best.centerX(), best.centerY(), rotation);
    }

    private static double stripLuminance(int[] r, int[] g, int[] b, int w, int h,
                                         int x0, int x1, int y0, int y1) {
        if (x1 <= x0 || y1 <= y0) {
            return 255;
        }
        double sum = 0;
        int count = 0;
        for (int y = y0; y <= y1; y += 2) {
            for (int x = x0; x < x1; x += 2) {
                int i = y * w + x;
                sum += 0.299 * r[i] + 0.587 * g[i] + 0.114 * b[i];
                count++;
            }
        }
        return count == 0 ? 255 : sum / count;
    }

    private static BufferedImage rotateQuarter(BufferedImage source, int rotation) {
        int w = source.getWidth();
        int h = source.getHeight();
        BufferedImage rotated = new BufferedImage(h, w, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = rotated.createGraphics();
        try {
            AffineTransform transform = new AffineTransform();
            if (rotation == 90) {
                transform.translate(h, 0);
                transform.rotate(Math.PI / 2);
            } else {
                transform.translate(0, w);
                transform.rotate(-Math.PI / 2);
            }
            graphics.drawImage(source, transform, null);
        } finally {
            graphics.dispose();
        }
        return rotated;
    }

    private static byte[] encodeJpeg(BufferedImage image) throws Exception {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            return null;
        }
        ImageWriter writer = writers.next();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ImageOutputStream stream = ImageIO.createImageOutputStream(output)) {
            writer.setOutput(stream);
            ImageWriteParam params = writer.getDefaultWriteParam();
            if (params.canWriteCompressed()) {
                params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                params.setCompressionQuality(JPEG_QUALITY);
            }
            writer.write(null, new IIOImage(image, null, null), params);
        } finally {
            writer.dispose();
        }
        return output.toByteArray();
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private record Detection(int minX, int minY, int width, int height,
                             double centerX, double centerY, int rotation) {
        Detection(int minX, int minY, int width, int height, double centerX, double centerY) {
            this(minX, minY, width, height, centerX, centerY, 0);
        }
    }
}
