package com.ex.backgroundremover;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.segmentation.Segmentation;
import com.google.mlkit.vision.segmentation.SegmentationMask;
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private static final int INK = Color.rgb(27, 38, 58);
    private static final int MUTED = Color.rgb(112, 124, 145);
    private static final int ACCENT = Color.rgb(89, 84, 242);
    private static final int BACKGROUND = Color.rgb(247, 248, 253);

    private final ExecutorService imageExecutor = Executors.newSingleThreadExecutor();
    private ActivityResultLauncher<String[]> openImageLauncher;
    private ActivityResultLauncher<String> saveImageLauncher;
    private ImageView imagePreview;
    private TextView emptyIcon;
    private TextView emptyTitle;
    private TextView emptyDescription;
    private TextView statusText;
    private Button removeButton;
    private ProgressBar progressBar;
    private Bitmap originalBitmap;
    private Bitmap resultBitmap;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        Window window = getWindow();
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            window.setNavigationBarContrastEnforced(false);
        }
        WindowInsetsControllerCompat bars = new WindowInsetsControllerCompat(window, window.getDecorView());
        bars.setAppearanceLightStatusBars(true);
        bars.setAppearanceLightNavigationBars(true);

        openImageLauncher = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri != null) loadImage(uri);
        });
        saveImageLauncher = registerForActivityResult(new ActivityResultContracts.CreateDocument("image/png"), uri -> {
            if (uri != null) saveResult(uri);
        });

        setContentView(createContent());
        View root = findViewById(android.R.id.content);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets systemInsets = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(0, systemInsets.top, 0, systemInsets.bottom);
            return insets;
        });
    }

    private View createContent() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BACKGROUND);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(22), dp(14), dp(22), dp(24));
        scroll.addView(page, new ScrollView.LayoutParams(-1, -2));

        LinearLayout topRow = new LinearLayout(this);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView logo = text("✦", 21, Color.WHITE, true);
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(round(ACCENT, 16));
        topRow.addView(logo, new LinearLayout.LayoutParams(dp(46), dp(46)));
        LinearLayout titleBlock = new LinearLayout(this);
        titleBlock.setOrientation(LinearLayout.VERTICAL);
        titleBlock.setPadding(dp(12), 0, 0, 0);
        titleBlock.addView(text("PIXELCUT", 11, ACCENT, true));
        titleBlock.addView(text("Background Remover", 19, INK, true));
        topRow.addView(titleBlock, new LinearLayout.LayoutParams(0, -2, 1));
        page.addView(topRow);

        TextView heading = text("Make your subject\nstand out.", 31, INK, true);
        heading.setPadding(0, dp(30), 0, dp(8));
        page.addView(heading);
        TextView intro = text("Remove the background from a photo in seconds.", 14, MUTED, false);
        page.addView(intro);

        FrameLayout previewCard = new FrameLayout(this);
        previewCard.setBackground(round(Color.WHITE, 24));
        previewCard.setClipToOutline(true);
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(-1, dp(320));
        previewParams.topMargin = dp(24);
        page.addView(previewCard, previewParams);

        imagePreview = new ImageView(this);
        imagePreview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        previewCard.addView(imagePreview, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout emptyState = new LinearLayout(this);
        emptyState.setGravity(Gravity.CENTER);
        emptyState.setOrientation(LinearLayout.VERTICAL);
        emptyState.setPadding(dp(24), dp(20), dp(24), dp(20));
        emptyIcon = text("＋", 34, ACCENT, true);
        emptyIcon.setGravity(Gravity.CENTER);
        emptyIcon.setBackground(round(Color.rgb(239, 239, 255), 20));
        emptyState.addView(emptyIcon, new LinearLayout.LayoutParams(dp(66), dp(66)));
        emptyTitle = text("Your image goes here", 17, INK, true);
        emptyTitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams emptyTitleParams = new LinearLayout.LayoutParams(-1, -2);
        emptyTitleParams.topMargin = dp(18);
        emptyState.addView(emptyTitle, emptyTitleParams);
        emptyDescription = text("Choose a JPG or PNG to get started", 13, MUTED, false);
        emptyDescription.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams descParams = new LinearLayout.LayoutParams(-1, -2);
        descParams.topMargin = dp(7);
        emptyState.addView(emptyDescription, descParams);
        previewCard.addView(emptyState, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout formatLine = new LinearLayout(this);
        formatLine.setGravity(Gravity.CENTER_VERTICAL);
        TextView format = text("  JPG  ·  PNG  ", 11, MUTED, true);
        format.setBackground(round(Color.rgb(239, 241, 247), 12));
        formatLine.addView(format, new LinearLayout.LayoutParams(-2, dp(30)));
        LinearLayout.LayoutParams formatParams = new LinearLayout.LayoutParams(-1, -2);
        formatParams.topMargin = dp(12);
        page.addView(formatLine, formatParams);

        statusText = text("Select an image to begin", 13, MUTED, false);
        statusText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(-1, -2);
        statusParams.topMargin = dp(16);
        page.addView(statusText, statusParams);

        progressBar = new ProgressBar(this);
        progressBar.setIndeterminate(true);
        progressBar.setVisibility(View.GONE);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(dp(28), dp(28));
        progressParams.gravity = Gravity.CENTER_HORIZONTAL;
        progressParams.topMargin = dp(10);
        page.addView(progressBar, progressParams);

        Button chooseButton = button("Choose a photo", ACCENT, Color.WHITE);
        LinearLayout.LayoutParams chooseParams = new LinearLayout.LayoutParams(-1, dp(56));
        chooseParams.topMargin = dp(18);
        page.addView(chooseButton, chooseParams);
        chooseButton.setOnClickListener(v -> openImageLauncher.launch(new String[]{"image/jpeg", "image/png"}));

        removeButton = button("Remove background", Color.rgb(226, 228, 237), MUTED);
        removeButton.setEnabled(false);
        LinearLayout.LayoutParams removeParams = new LinearLayout.LayoutParams(-1, dp(56));
        removeParams.topMargin = dp(10);
        page.addView(removeButton, removeParams);
        removeButton.setOnClickListener(v -> removeBackground());

        Button saveButton = button("Save transparent PNG", Color.WHITE, ACCENT);
        saveButton.setBackground(roundStroke(Color.WHITE, 18, Color.rgb(222, 222, 246)));
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(-1, dp(54));
        saveParams.topMargin = dp(10);
        page.addView(saveButton, saveParams);
        saveButton.setOnClickListener(v -> {
            if (resultBitmap != null) showSaveNameDialog();
            else Toast.makeText(this, "Remove the background first", Toast.LENGTH_SHORT).show();
        });

        TextView footnote = text("Works best with photos of people", 12, MUTED, false);
        footnote.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footParams = new LinearLayout.LayoutParams(-1, -2);
        footParams.topMargin = dp(18);
        page.addView(footnote, footParams);
        return scroll;
    }

    private void loadImage(Uri uri) {
        try (InputStream stream = getContentResolver().openInputStream(uri)) {
            Bitmap decoded = BitmapFactory.decodeStream(stream);
            if (decoded == null) throw new IllegalArgumentException("Unsupported image");
            originalBitmap = decoded.copy(Bitmap.Config.ARGB_8888, true);
            resultBitmap = null;
            imagePreview.setImageBitmap(originalBitmap);
            emptyIcon.setVisibility(View.GONE);
            emptyTitle.setVisibility(View.GONE);
            emptyDescription.setVisibility(View.GONE);
            statusText.setText("Ready to remove the background");
            removeButton.setEnabled(true);
            removeButton.setBackground(round(ACCENT, 18));
            removeButton.setTextColor(Color.WHITE);
        } catch (Exception exception) {
            Toast.makeText(this, "Could not open this image", Toast.LENGTH_SHORT).show();
        }
    }

    private void removeBackground() {
        if (originalBitmap == null) return;
        setBusy(true);
        statusText.setText("Removing background…");
        SelfieSegmenterOptions options = new SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                .build();
        Segmentation.getClient(options)
                .process(InputImage.fromBitmap(originalBitmap, 0))
                .addOnSuccessListener(mask -> imageExecutor.execute(() -> {
                    Bitmap output = applyMask(originalBitmap, mask);
                    runOnUiThread(() -> {
                        resultBitmap = output;
                        imagePreview.setImageBitmap(output);
                        statusText.setText("Background removed — ready to save as PNG");
                        setBusy(false);
                    });
                }))
                .addOnFailureListener(error -> {
                    statusText.setText("Could not process this image. Try another photo.");
                    setBusy(false);
                    Toast.makeText(this, "Background removal failed", Toast.LENGTH_LONG).show();
                });
    }

    private Bitmap applyMask(Bitmap source, SegmentationMask mask) {
        int width = source.getWidth();
        int height = source.getHeight();
        Bitmap output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        int[] pixels = new int[width * height];
        source.getPixels(pixels, 0, width, 0, 0, width, height);
        ByteBuffer confidence = mask.getBuffer();
        int maskWidth = mask.getWidth();
        int maskHeight = mask.getHeight();
        for (int y = 0; y < height; y++) {
            int my = Math.min(maskHeight - 1, (int) ((long) y * maskHeight / height));
            for (int x = 0; x < width; x++) {
                int mx = Math.min(maskWidth - 1, (int) ((long) x * maskWidth / width));
                float probability = confidence.getFloat((my * maskWidth + mx) * 4);
                float alpha = Math.max(0f, Math.min(1f, (probability - 0.18f) / 0.64f));
                alpha = alpha * alpha * (3f - 2f * alpha);
                int old = pixels[y * width + x];
                pixels[y * width + x] = Color.argb(Math.round(alpha * 255f), Color.red(old), Color.green(old), Color.blue(old));
            }
        }
        output.setPixels(pixels, 0, width, 0, 0, width, height);
        return output;
    }

    private void showSaveNameDialog() {
        android.widget.EditText nameInput = new android.widget.EditText(this);
        nameInput.setSingleLine(true);
        nameInput.setText("background-removed");
        nameInput.setSelection(nameInput.getText().length());
        nameInput.setHint("Nama file");
        nameInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        nameInput.setPadding(dp(16), dp(12), dp(16), dp(12));

        LinearLayout dialogContent = new LinearLayout(this);
        dialogContent.setOrientation(LinearLayout.VERTICAL);
        dialogContent.setPadding(dp(24), dp(8), dp(24), 0);
        dialogContent.addView(text("Masukkan nama untuk PNG transparan.", 14, MUTED, false));
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(-1, -2);
        inputParams.topMargin = dp(12);
        dialogContent.addView(nameInput, inputParams);

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Nama file")
                .setView(dialogContent)
                .setNegativeButton("Batal", (dialog, which) -> dialog.dismiss())
                .setPositiveButton("Lanjutkan", (dialog, which) -> {
                    String fileName = nameInput.getText().toString().trim();
                    fileName = fileName.replaceAll("[\\\\/:*?\\\"<>|]", "_");
                    fileName = fileName.replaceAll("(?i)\\\\.png$", "").trim();
                    if (fileName.isEmpty()) fileName = "background-removed";
                    saveImageLauncher.launch(fileName + ".png");
                })
                .show();
    }

    private void saveResult(Uri uri) {
        if (resultBitmap == null) return;
        try (OutputStream output = getContentResolver().openOutputStream(uri)) {
            if (output == null || !resultBitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                throw new IllegalStateException("Could not write image");
            }
            Toast.makeText(this, "Transparent PNG saved", Toast.LENGTH_SHORT).show();
        } catch (Exception exception) {
            Toast.makeText(this, "Could not save image", Toast.LENGTH_SHORT).show();
        }
    }

    private void setBusy(boolean busy) {
        progressBar.setVisibility(busy ? View.VISIBLE : View.GONE);
        removeButton.setEnabled(!busy && originalBitmap != null);
    }

    private Button button(String label, int background, int foreground) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(15);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setTextColor(foreground);
        button.setAllCaps(false);
        button.setBackground(round(background, 18));
        return button;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        if (bold) text.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return text;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private GradientDrawable roundStroke(int color, int radius, int stroke) {
        GradientDrawable drawable = round(color, radius);
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        imageExecutor.shutdown();
        super.onDestroy();
    }
}
