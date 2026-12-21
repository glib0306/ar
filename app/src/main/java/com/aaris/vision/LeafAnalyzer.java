package com.aaris.vision;

import android.graphics.Bitmap;

import org.opencv.android.Utils;
import org.opencv.core.Core;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.MatOfDouble;
import org.opencv.core.MatOfPoint;
import org.opencv.core.Scalar;
import org.opencv.core.Size;
import org.opencv.imgproc.Imgproc;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;

/**
 * On-device image processing with OpenCV (SRS 6.1 computer vision, phase 3 image preprocessing):
 * photo quality checks, and a colour-based leaf analysis that measures how much of a leaf is
 * discoloured (yellow, brown or dark spots) and how much of a top-down photo is green cover.
 *
 * This measures colour, not causes: spots can come from disease, pests, nutrient deficiency,
 * sun scorch or dirt. It works best on one leaf against a plain, non-green background.
 */
public final class LeafAnalyzer {
    /** OpenCV hue is 0–179. Healthy leaf green: hue 30–90 with some colour and light. */
    static final int GREEN_HUE_MIN = 30;
    static final int GREEN_HUE_MAX = 90;
    static final int GREEN_SAT_MIN = 45;
    static final int GREEN_VAL_MIN = 35;
    /** Darker than this is shadow or background, not tissue. */
    static final int DARK_VAL = 25;
    /**
     * Discoloured tissue: yellow, brown or reddish (hue up to 30 or from 165) with clear colour.
     * Chosen on PlantVillage photos (tools/tune_leaf_spots.py): healthy tomato, potato, apple and
     * grape leaves read under 1 %, while pale veins, glare and dark-green tissue are not counted.
     */
    static final int SPOT_HUE_MAX = 30;
    static final int SPOT_HUE_WRAP = 165;
    static final int SPOT_SAT_MIN = 50;
    static final int SPOT_VAL_MIN = 40;
    /** From this share of the leaf (%) a photo counts as lightly affected. Healthy PlantVillage leaves read below it. */
    public static final double LIGHT_PCT = 0.25;
    static final int WORK_SIZE = 800;
    static final double BLUR_LIMIT = 60;

    private static Boolean loaded;

    public static final class Result {
        public int width;
        public int height;
        /** Variance of the Laplacian: higher is sharper. */
        public double sharpness;
        /** Mean brightness 0–255. */
        public double brightness;
        /** Share of the whole photo that is green, 0–100. */
        public double greenCoverPct;
        /** Share of the photo taken by the leaf outline, 0–100. */
        public double leafPct;
        /** Share of the leaf that is discoloured, 0–100. */
        public double spotPct;
        public int spotCount;
        /** The photo at working size with the leaf outlined in green and spots in red. */
        public Bitmap annotated;

        public boolean blurry() {
            return sharpness < BLUR_LIMIT;
        }

        public boolean leafFound() {
            return leafPct >= 2;
        }

        /** One-line photo check. */
        public String quality() {
            return quality(s -> s);
        }

        /** One-line photo check; {@code tr} translates each English sentence or format string. */
        public String quality(UnaryOperator<String> tr) {
            List<String> issues = new ArrayList<>();
            if (blurry()) {
                issues.add(tr.apply("blurry (hold still and tap to focus)"));
            }
            if (brightness < 50) {
                issues.add(tr.apply("too dark"));
            } else if (brightness > 225) {
                issues.add(tr.apply("over-exposed"));
            }
            return issues.isEmpty() ? String.format(Locale.US, tr.apply("Photo check: sharp and well lit (sharpness %.0f)."), sharpness)
                    : String.format(Locale.US, tr.apply("Photo check: %s. Results may be less reliable."), String.join(", ", issues));
        }

        /** Plain-language summary of the leaf measurement. */
        public String summary() {
            return summary(s -> s);
        }

        /** Plain-language summary; {@code tr} translates each English sentence or format string. */
        public String summary(UnaryOperator<String> tr) {
            if (!leafFound()) {
                return String.format(Locale.US, tr.apply("Leaf analysis: no leaf found. Green cover %.0f %% of the photo."), greenCoverPct);
            }
            return String.format(Locale.US, spotCount == 1
                            ? tr.apply("Leaf analysis: %.1f %% of the leaf is yellow or brown (%d spot); the leaf fills %.0f %% of the photo.")
                            : tr.apply("Leaf analysis: %.1f %% of the leaf is yellow or brown (%d spots); the leaf fills %.0f %% of the photo."),
                    spotPct, spotCount, leafPct)
                    + "\n" + tr.apply(severityHint(spotPct))
                    + "\n" + tr.apply("Dark or black lesions may be under-counted; trust your own look at the leaf first.");
        }
    }

    private LeafAnalyzer() {
    }

    /** Loads the OpenCV native library once. Returns false where it is not available. */
    public static synchronized boolean available() {
        if (loaded == null) {
            try {
                System.loadLibrary("opencv_java4");
                loaded = true;
            } catch (UnsatisfiedLinkError e) {
                loaded = false;
            }
        }
        return loaded;
    }

    /** A rough guide from the discoloured share of the leaf (as used for leaf-spot severity scales). */
    public static String severityHint(double spotPct) {
        if (spotPct < LIGHT_PCT) {
            return "Little or no yellow or brown tissue.";
        }
        if (spotPct < 5) {
            return "Light: a few spots. Check other leaves.";
        }
        if (spotPct < 25) {
            return "Moderate: check the cause and nearby plants.";
        }
        return "Severe: much of the leaf is affected.";
    }

    /** Whether an HSV pixel (OpenCV ranges) counts as healthy green tissue. */
    public static boolean isGreen(int h, int s, int v) {
        return h >= GREEN_HUE_MIN && h <= GREEN_HUE_MAX && s >= GREEN_SAT_MIN && v >= GREEN_VAL_MIN;
    }

    /** Whether an HSV pixel (OpenCV ranges) counts as discoloured (yellow, brown or reddish) tissue. */
    public static boolean isSpot(int h, int s, int v) {
        return (h <= SPOT_HUE_MAX || h >= SPOT_HUE_WRAP) && s >= SPOT_SAT_MIN && v >= SPOT_VAL_MIN;
    }

    /** Analyses a photo. Requires {@link #available()}. */
    public static Result analyse(Bitmap photo) {
        Mat rgba = new Mat();
        Utils.bitmapToMat(photo.copy(Bitmap.Config.ARGB_8888, false), rgba);
        Mat rgb = new Mat();
        Imgproc.cvtColor(rgba, rgb, Imgproc.COLOR_RGBA2RGB);
        rgba.release();
        double scale = (double) WORK_SIZE / Math.max(rgb.cols(), rgb.rows());
        if (scale < 1) {
            Mat small = new Mat();
            Imgproc.resize(rgb, small, new Size(Math.round(rgb.cols() * scale), Math.round(rgb.rows() * scale)), 0, 0, Imgproc.INTER_AREA);
            rgb.release();
            rgb = small;
        }
        Result r = new Result();
        r.width = rgb.cols();
        r.height = rgb.rows();
        double total = (double) r.width * r.height;

        // Quality: sharpness from the Laplacian, brightness from grey levels.
        Mat gray = new Mat();
        Imgproc.cvtColor(rgb, gray, Imgproc.COLOR_RGB2GRAY);
        Mat lap = new Mat();
        Imgproc.Laplacian(gray, lap, CvType.CV_64F);
        MatOfDouble mean = new MatOfDouble();
        MatOfDouble std = new MatOfDouble();
        Core.meanStdDev(lap, mean, std);
        r.sharpness = std.get(0, 0)[0] * std.get(0, 0)[0];
        r.brightness = Core.mean(gray).val[0];
        lap.release();
        gray.release();

        // Green tissue.
        Mat hsv = new Mat();
        Imgproc.cvtColor(rgb, hsv, Imgproc.COLOR_RGB2HSV);
        Mat green = new Mat();
        Core.inRange(hsv, new Scalar(GREEN_HUE_MIN, GREEN_SAT_MIN, GREEN_VAL_MIN), new Scalar(GREEN_HUE_MAX, 255, 255), green);
        r.greenCoverPct = 100.0 * Core.countNonZero(green) / total;

        // Leaf outline: close gaps in the green area and fill each large outline, which takes in spots inside it.
        Mat closed = new Mat();
        Mat kernel = Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, new Size(15, 15));
        Imgproc.morphologyEx(green, closed, Imgproc.MORPH_CLOSE, kernel);
        List<MatOfPoint> outlines = new ArrayList<>();
        Mat hierarchy = new Mat();
        Imgproc.findContours(closed, outlines, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE);
        List<MatOfPoint> leaves = new ArrayList<>();
        for (MatOfPoint c : outlines) {
            if (Imgproc.contourArea(c) >= total * 0.01) {
                leaves.add(c);
            }
        }
        Mat leaf = Mat.zeros(rgb.size(), CvType.CV_8UC1);
        Imgproc.drawContours(leaf, leaves, -1, new Scalar(255), Imgproc.FILLED);
        // Ignore shadow-dark pixels inside the outline.
        Mat lit = new Mat();
        Core.inRange(hsv, new Scalar(0, 0, DARK_VAL), new Scalar(179, 255, 255), lit);
        Core.bitwise_and(leaf, lit, leaf);
        double leafArea = Core.countNonZero(leaf);
        r.leafPct = 100.0 * leafArea / total;

        // Spots: yellow, brown or reddish tissue inside the leaf, cleaned of single-pixel noise.
        Mat notGreen = new Mat();
        Core.inRange(hsv, new Scalar(0, SPOT_SAT_MIN, SPOT_VAL_MIN), new Scalar(SPOT_HUE_MAX, 255, 255), notGreen);
        Mat reddish = new Mat();
        Core.inRange(hsv, new Scalar(SPOT_HUE_WRAP, SPOT_SAT_MIN, SPOT_VAL_MIN), new Scalar(179, 255, 255), reddish);
        Core.bitwise_or(notGreen, reddish, notGreen);
        reddish.release();
        Mat spots = new Mat();
        Core.bitwise_and(leaf, notGreen, spots);
        Imgproc.morphologyEx(spots, spots, Imgproc.MORPH_OPEN, Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, new Size(3, 3)));
        List<MatOfPoint> spotOutlines = new ArrayList<>();
        Imgproc.findContours(spots.clone(), spotOutlines, new Mat(), Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE);
        double minSpot = Math.max(12, total * 0.00003);
        List<MatOfPoint> counted = new ArrayList<>();
        for (MatOfPoint c : spotOutlines) {
            if (Imgproc.contourArea(c) >= minSpot) {
                counted.add(c);
            }
        }
        r.spotCount = counted.size();
        r.spotPct = leafArea > 0 ? 100.0 * Core.countNonZero(spots) / leafArea : 0;

        // Annotated picture.
        Mat out = rgb.clone();
        Imgproc.drawContours(out, leaves, -1, new Scalar(61, 220, 90), 3);
        Imgproc.drawContours(out, counted, -1, new Scalar(255, 40, 40), 2);
        Bitmap bmp = Bitmap.createBitmap(out.cols(), out.rows(), Bitmap.Config.ARGB_8888);
        Utils.matToBitmap(out, bmp);
        r.annotated = bmp;

        for (Mat m : new Mat[]{rgb, hsv, green, closed, kernel, hierarchy, leaf, lit, notGreen, spots, out, mean, std}) {
            m.release();
        }
        return r;
    }

    /**
     * Image preprocessing for the classifier: centre square crop and an area-averaged resize, which
     * keeps fine detail better than plain bilinear scaling when shrinking large camera photos.
     */
    public static Bitmap squareResize(Bitmap source, int size) {
        int side = Math.min(source.getWidth(), source.getHeight());
        Bitmap crop = Bitmap.createBitmap(source, (source.getWidth() - side) / 2, (source.getHeight() - side) / 2, side, side);
        Mat m = new Mat();
        Utils.bitmapToMat(crop.copy(Bitmap.Config.ARGB_8888, false), m);
        Mat resized = new Mat();
        Imgproc.resize(m, resized, new Size(size, size), 0, 0, side > size ? Imgproc.INTER_AREA : Imgproc.INTER_LINEAR);
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Utils.matToBitmap(resized, out);
        m.release();
        resized.release();
        return out;
    }
}
