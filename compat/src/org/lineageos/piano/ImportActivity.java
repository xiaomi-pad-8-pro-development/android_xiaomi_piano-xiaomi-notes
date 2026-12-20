package org.lineageos.piano;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Convert a single content URI into an app-native import. Never edit the original. */
public final class ImportActivity extends Activity implements Runnable,
        DialogInterface.OnClickListener, DialogInterface.OnCancelListener {
    private static final String[] TYPES = {"image/jpeg", "image/png", "image/webp", "text/plain", "text/markdown", "text/x-markdown"};
    private static final int PICK = 17;
    private Uri uri;
    private String type;
    private String text;
    private String error;
    private boolean picking;

    private String label(String english, String malay, String chinese) {
        String language = getResources().getConfiguration().getLocales().get(0).getLanguage();
        if ("ms".equals(language)) return malay;
        if ("zh".equals(language)) return chinese;
        return english;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null && state.getBoolean("picking")) {
            picking = true;
            return;
        }
        Intent intent = getIntent();
        try {
            if (Intent.ACTION_VIEW.equals(intent.getAction())) {
                uri = intent.getData();
            } else if (Intent.ACTION_SEND.equals(intent.getAction())) {
                uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
                if (uri == null && intent.getClipData() != null && intent.getClipData().getItemCount() == 1)
                    uri = intent.getClipData().getItemAt(0).getUri();
            }
        } catch (RuntimeException malformed) {
            finish();
            return;
        }
        type = intent.getType();
        if (uri == null) {
            pick();
            return;
        }
        new AlertDialog.Builder(this).setTitle("Xiaomi Notes")
                .setMessage(label("Import a copy and leave the original unchanged?", "Import salinan dan kekalkan fail asal?", "导入副本并保留原文件？"))
                .setPositiveButton(label("Import", "Import", "导入"), this).setNegativeButton(android.R.string.cancel, this)
                .setNeutralButton(label("Choose another file", "Pilih fail lain", "选择其他文件"), this).setOnCancelListener(this).show();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("picking", picking);
        super.onSaveInstanceState(state);
    }

    @Override public void onCancel(DialogInterface dialog) { finish(); }

    @Override public void onClick(DialogInterface dialog, int button) {
        if (button == DialogInterface.BUTTON_POSITIVE) begin();
        else if (button == DialogInterface.BUTTON_NEUTRAL) pick();
        else finish();
    }

    private void pick() {
        picking = true;
        try {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                    .putExtra(Intent.EXTRA_MIME_TYPES, TYPES), PICK);
        } catch (android.content.ActivityNotFoundException missing) {
            Toast.makeText(this, label("No file picker available", "Pemilih fail tidak tersedia", "没有可用的文件选择器"), Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        picking = false;
        if (request != PICK || result != RESULT_OK || data == null || data.getData() == null) {
            finish();
            return;
        }
        uri = data.getData();
        type = data.getType();
        begin();
    }

    private void begin() {
        new Thread(this, "PianoFileImport").start();
    }

    @Override public void run() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            try {
                if (!"content".equals(uri.getScheme()) || uri.getAuthority() == null
                        || uri.getPath() == null || !uri.getPath().contains("/"))
                    throw new IOException();
                if (type == null || !Arrays.asList(TYPES).contains(type))
                    type = getContentResolver().getType(uri);
                if (!Arrays.asList(TYPES).contains(type)) throw new IOException();
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new IOException();
                    if (type.startsWith("image/")) {
                        BitmapFactory.Options bounds = new BitmapFactory.Options();
                        bounds.inJustDecodeBounds = true;
                        BitmapFactory.decodeStream(in, null, bounds);
                        if (bounds.outWidth <= 0 || bounds.outHeight <= 0
                                || (long) bounds.outWidth * bounds.outHeight > 64000000L
                                || !type.equals(bounds.outMimeType)) throw new IOException();
                    } else {
                        try {
                            text = readText(in);
                        } catch (IOException invalid) {
                            error = label("Choose a nonempty UTF-8 file up to 256 KiB.",
                                    "Pilih fail UTF-8 yang tidak kosong sehingga 256 KiB.",
                                    "请选择不超过 256 KiB 的非空 UTF-8 文件。");
                        }
                    }
                }
            } catch (IOException | RuntimeException failure) {
                error = label("Cannot import this file. Check its format, size and read access.", "Semak format, saiz dan kebenaran untuk membaca fail ini.", "无法导入。请检查文件格式、大小和读取权限。");
            }
            runOnUiThread(this);
            return;
        }
        if (isFinishing() || isDestroyed()) return;
        try {
            if (error == null) openCopy();
        } catch (Exception | LinkageError failure) {
            error = label("The editor could not open the file.", "Editor tidak dapat membuka fail ini.", "编辑器无法打开此文件。");
        }
        if (error != null) Toast.makeText(this, error, Toast.LENGTH_LONG).show();
        finish();
    }

    static String readText(InputStream in) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        for (int n; (n = in.read(buf)) != -1;) {
            // EXTRA_TEXT travels through Binder as UTF-16.
            if (bytes.size() + n > 256 * 1024) throw new IOException("Text too large");
            bytes.write(buf, 0, n);
        }
        String value = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes.toByteArray())).toString();
        if (value.startsWith("\ufeff")) value = value.substring(1);
        if (value.isEmpty() || value.indexOf(0) >= 0) throw new IOException("Invalid text");
        return value;
    }

    private void grant(Intent target) {
        target.setClipData(ClipData.newRawUri("Import", uri));
        target.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    }
    private void openCopy() {
        Intent share = new Intent(Intent.ACTION_SEND).setClassName(this,
                "com.miui.notes.notesui.feature.note.presentation.share.ExternalShareActivity");
        if (text == null) {
            share.setType(type).putExtra(Intent.EXTRA_STREAM, uri);
            grant(share);
        } else {
            share.setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                    .putExtra("isMarkDown", !"text/plain".equals(type));
        }
        startActivity(share);
    }
}
