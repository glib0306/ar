package com.aaris.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;

import com.aaris.core.QrCodes;
import com.aaris.core.Result;
import com.google.zxing.common.BitMatrix;

import java.io.OutputStream;

/**
 * A printable QR label: the code with the ID and a short description under it, black on white
 * so it prints and scans well. Saved as a PNG the user can print or laminate.
 */
public class QrLabelActivity extends BaseActivity {
    public static final String EXTRA_PAYLOAD = "payload";
    public static final String EXTRA_TITLE = "title";
    public static final String EXTRA_SUBTITLE = "subtitle";

    private Bitmap label;

    private final ActivityResultLauncher<String> saver = registerForActivityResult(
            new ActivityResultContracts.CreateDocument() {
                @NonNull
                @Override
                public Intent createIntent(@NonNull Context c, @NonNull String name) {
                    return super.createIntent(c, name).setType("image/png");
                }
            }, this::save);

    public static Intent intent(Context c, String kind, String id, String subtitle) {
        return new Intent(c, QrLabelActivity.class).putExtra(EXTRA_PAYLOAD, QrCodes.payload(kind, id))
                .putExtra(EXTRA_TITLE, id).putExtra(EXTRA_SUBTITLE, subtitle);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        String payload = getIntent().getStringExtra(EXTRA_PAYLOAD);
        String title = getIntent().getStringExtra(EXTRA_TITLE);
        String subtitle = getIntent().getStringExtra(EXTRA_SUBTITLE);
        label = render(payload, title, subtitle);

        LinearLayout root = Ui.column(this, 0);
        root.addView(Chrome.header(this, true, null));
        ScrollView sv = new ScrollView(this);
        LinearLayout body = Ui.column(this, 14);
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        TextView heading = Chrome.text(this, "QR label", 22, Chrome.WHITE, true);
        Chrome.glow(heading);
        body.addView(heading);
        body.addView(Chrome.text(this, "Print it, cover it with clear tape or laminate it, and fix it where the camera can see it. "
                + "Scanning it in AARIS opens this record.", 14, Chrome.TEXT_DIM, false));
        ImageView img = new ImageView(this);
        img.setImageBitmap(label);
        img.setAdjustViewBounds(true);
        img.setContentDescription(String.format(I18n.t("QR label for %s"), title));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 16);
        lp.bottomMargin = Ui.dp(this, 16);
        body.addView(img, lp);
        body.addView(Chrome.action(this, "Save label as an image", Glyph.Kind.SAVE, true,
                v -> saver.launch("aaris-label-" + title.replaceAll("[^A-Za-z0-9_-]+", "_") + ".png")));
        body.addView(Chrome.text(this, I18n.label("Code content:") + payload, 12, Chrome.TEXT_DIM, false));
    }

    /** 900 px wide label: QR on top, ID in bold and the description under it. */
    static Bitmap render(String payload, String title, String subtitle) {
        int w = 900;
        int qr = 760;
        BitMatrix m = QrCodes.encode(payload, qr);
        int h = qr + 220;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(Color.WHITE);
        int left = (w - m.getWidth()) / 2;
        int[] row = new int[m.getWidth()];
        for (int y = 0; y < m.getHeight(); y++) {
            for (int x = 0; x < m.getWidth(); x++) {
                row[x] = m.get(x, y) ? Color.BLACK : Color.WHITE;
            }
            b.setPixels(row, 0, m.getWidth(), left, 20 + y, m.getWidth(), 1);
        }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.BLACK);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(fit(p, title, 72, w - 60));
        c.drawText(title, w / 2f, 20 + m.getHeight() + 90, p);
        if (subtitle != null && !subtitle.isEmpty()) {
            p.setTypeface(Typeface.DEFAULT);
            p.setTextSize(fit(p, subtitle, 40, w - 60));
            c.drawText(subtitle, w / 2f, 20 + m.getHeight() + 160, p);
        }
        return b;
    }

    private static float fit(Paint p, String s, float size, float max) {
        p.setTextSize(size);
        float width = p.measureText(s);
        return width <= max ? size : size * max / width;
    }

    private void save(Uri uri) {
        if (uri == null) {
            return;
        }
        call(() -> {
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                if (out == null) {
                    return Result.fail("Could not open the file.");
                }
                label.compress(Bitmap.CompressFormat.PNG, 100, out);
            }
            return Result.ok(Boolean.TRUE);
        }, ok -> toast("Label saved."));
    }
}
