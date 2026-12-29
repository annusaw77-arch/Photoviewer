package com.annur.photo_viewer;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int PICK_IMAGE = 1001;
    private ImageView photoView;
    private TextView emptyMessage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(15, 17, 22));
        root.setPadding(dp(18), dp(18), dp(18), dp(18));

        TextView title = new TextView(this);
        title.setText("Photo Viewer");
        title.setTextColor(Color.WHITE);
        title.setTextSize(24);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title, new LinearLayout.LayoutParams(-1, dp(52)));

        TextView subtitle = new TextView(this);
        subtitle.setText("Your photos, displayed simply.");
        subtitle.setTextColor(Color.LTGRAY);
        subtitle.setTextSize(14);
        root.addView(subtitle, new LinearLayout.LayoutParams(-1, dp(30)));

        FrameLayout viewer = new FrameLayout(this);
        viewer.setBackgroundColor(Color.rgb(25, 28, 35));
        LinearLayout.LayoutParams viewerParams =
                new LinearLayout.LayoutParams(-1, 0, 1f);
        viewerParams.topMargin = dp(12);
        viewerParams.bottomMargin = dp(16);
        root.addView(viewer, viewerParams);

        photoView = new ImageView(this);
        photoView.setAdjustViewBounds(true);
        photoView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        photoView.setVisibility(View.GONE);
        viewer.addView(photoView, new FrameLayout.LayoutParams(-1, -1));

        emptyMessage = new TextView(this);
        emptyMessage.setText("No photo selected\n\nChoose an image from your device to view it here.");
        emptyMessage.setTextColor(Color.LTGRAY);
        emptyMessage.setTextSize(16);
        emptyMessage.setGravity(Gravity.CENTER);
        emptyMessage.setPadding(dp(28), dp(28), dp(28), dp(28));
        viewer.addView(emptyMessage, new FrameLayout.LayoutParams(-1, -1));

        Button chooseButton = new Button(this);
        chooseButton.setText("Choose Photo");
        chooseButton.setAllCaps(false);
        chooseButton.setTextSize(16);
        chooseButton.setOnClickListener(v -> openImagePicker());
        root.addView(chooseButton, new LinearLayout.LayoutParams(-1, dp(54)));

        TextView footer = new TextView(this);
        footer.setText("Private by design • Photos stay on your device");
        footer.setTextColor(Color.GRAY);
        footer.setTextSize(12);
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footerParams =
                new LinearLayout.LayoutParams(-1, dp(38));
        root.addView(footer, footerParams);

        setContentView(root);
    }

    private void openImagePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(intent, PICK_IMAGE);
        } catch (Exception e) {
            Toast.makeText(this, "Unable to open photo picker.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_IMAGE && resultCode == RESULT_OK && data != null) {
            Uri imageUri = data.getData();
            if (imageUri != null) {
                try {
                    getContentResolver().takePersistableUriPermission(
                            imageUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (SecurityException ignored) {
                    // Some document providers do not offer persistable permissions.
                }
                photoView.setImageURI(imageUri);
                photoView.setVisibility(View.VISIBLE);
                emptyMessage.setVisibility(View.GONE);
            }
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
