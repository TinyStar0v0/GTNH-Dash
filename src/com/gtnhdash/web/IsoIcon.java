package com.gtnhdash.web;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import javax.imageio.ImageIO;

/**
 * Composes the "rendered block" look (isometric cube, 3 faces, shaded) from the game's own 16x16
 * sprites: casing on top/right, machine front over the casing on the left face.
 *
 * The wiki serves exactly this style as pre-rendered webp; generating it here keeps the panel
 * offline and works for every machine that has textures in the jar.
 */
public final class IsoIcon {

    private IsoIcon() {}

    public static byte[] render(byte[] frontPng, byte[] topPng, byte[] sidePng, byte[] casingPng, int size) {
        BufferedImage front = decode(frontPng);
        BufferedImage top = decode(topPng);
        BufferedImage side = decode(sidePng);
        BufferedImage casing = decode(casingPng);
        if (top == null) top = casing;
        if (side == null) side = casing;
        if (top == null) top = side;
        if (side == null) side = top;
        if (front == null) front = side;
        if (top == null && side == null) return null;

        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        double w = size * 0.86;               // cube width
        double cx = size / 2.0;
        double rhombus = w * 0.5;             // full height of the top rhombus
        double sideH = w * 0.55;              // vertical face height
        double yA = size * 0.5 - (rhombus + sideH) / 2;  // top vertex
        double yB = yA + rhombus / 2;                    // left / right vertices
        double xL = cx - w / 2, xR = cx + w / 2;

        // right face: B(xR,yB) -> C(cx,yB+rhombus/2) -> down sideH
        drawFace(g, side, xR, yB, -w / 2, rhombus / 2, 0, sideH, 0.60);
        // left face: D(xL,yB) -> C -> down sideH, casing then the machine front overlay
        drawFace(g, side, xL, yB, w / 2, rhombus / 2, 0, sideH, 0.84);
        drawFace(g, front, xL, yB, w / 2, rhombus / 2, 0, sideH, 0.94);
        // top face: A(cx,yA) -> B -> C -> D
        drawFace(g, top, cx, yA, w / 2, rhombus / 2, -w / 2, rhombus / 2, 1.10);

        g.dispose();
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream(8192);
            ImageIO.write(out, "png", bos);
            return bos.toByteArray();
        } catch (IOException e) {
            return null;
        }
    }

    /** Maps the source sprite onto a parallelogram (origin + U + V) with a brightness factor. */
    private static void drawFace(Graphics2D g, BufferedImage src, double ox, double oy, double ux, double uy, double vx,
        double vy, double shade) {
        if (src == null) return;
        int s = src.getWidth() <= 0 ? 16 : src.getWidth();
        AffineTransform t = new AffineTransform(ux / s, uy / s, vx / s, vy / s, ox, oy);
        java.awt.image.RescaleOp op = new java.awt.image.RescaleOp(
            new float[] { (float) shade, (float) shade, (float) shade, 1f },
            new float[] { 0, 0, 0, 0 },
            null);
        BufferedImage shaded = src;
        try {
            if (Math.abs(shade - 1.0) > 0.02) shaded = op.filter(src, null);
        } catch (Throwable ignored) {
            shaded = src;
        }
        java.awt.Shape old = g.getClip();
        g.drawImage(shaded, t, null);
        g.setClip(old);
    }

    private static BufferedImage decode(byte[] png) {
        if (png == null || png.length == 0) return null;
        try {
            return ImageIO.read(new ByteArrayInputStream(png));
        } catch (IOException e) {
            return null;
        }
    }
}
