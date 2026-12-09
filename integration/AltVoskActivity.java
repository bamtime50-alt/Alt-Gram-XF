package tw.nekomimi.nekogram.settings;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class AltVoskActivity extends Activity {
    private static final int PICK_AUDIO = 701;
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final String PREFS = "alt_vosk";
    private static final String KEY_MODEL = "selected_model";
    private final List<ModelInfo> catalog = new ArrayList<>();
    private LinearLayout content;
    private TextView status;
    private TextView result;
    private ProgressBar progress;

    private static final class ModelInfo {
        final String id, language, size;
        ModelInfo(String id, String language, String size) {
            this.id = id; this.language = language; this.size = size;
        }
        String url() { return "https://alphacephei.com/vosk/models/" + id + ".zip"; }
    }

    private void add(String id, String language, String size) { catalog.add(new ModelInfo(id, language, size)); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("Офлайн-распознавание Vosk");
        buildCatalog();
        buildUi();
        if (getIntent() != null && Intent.ACTION_SEND.equals(getIntent().getAction())) {
            Uri shared = getIntent().getParcelableExtra(Intent.EXTRA_STREAM);
            if (shared != null) transcribe(shared);
        }
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (Intent.ACTION_SEND.equals(intent.getAction())) {
            Uri shared = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (shared != null) transcribe(shared);
        }
    }

    private void buildCatalog() {
        add("vosk-model-small-ru-0.22", "Русский", "45 МБ");
        add("vosk-model-small-en-us-0.15", "Английский (США)", "40 МБ");
        add("vosk-model-small-en-in-0.4", "Английский (Индия)", "36 МБ");
        add("vosk-model-small-de-0.15", "Немецкий", "45 МБ");
        add("vosk-model-small-fr-0.22", "Французский", "41 МБ");
        add("vosk-model-small-es-0.42", "Испанский", "39 МБ");
        add("vosk-model-small-it-0.22", "Итальянский", "48 МБ");
        add("vosk-model-small-nl-0.22", "Нидерландский", "39 МБ");
        add("vosk-model-small-pt-0.3", "Португальский", "31 МБ");
        add("vosk-model-small-tr-0.3", "Турецкий", "35 МБ");
        add("vosk-model-small-vn-0.4", "Вьетнамский", "32 МБ");
        add("vosk-model-small-cn-0.22", "Китайский", "42 МБ");
        add("vosk-model-small-fa-0.42", "Персидский", "53 МБ");
        add("vosk-model-small-ja-0.22", "Японский", "48 МБ");
        add("vosk-model-small-hi-0.22", "Хинди", "42 МБ");
        add("vosk-model-small-pl-0.22", "Польский", "50 МБ");
        add("vosk-model-small-uk-v3-nano", "Украинский (Nano)", "73 МБ");
        add("vosk-model-small-kz-0.42", "Казахский", "58 МБ");
        add("vosk-model-small-eo-0.42", "Эсперанто", "42 МБ");
        add("vosk-model-small-ca-0.4", "Каталанский", "42 МБ");
        add("vosk-model-small-uz-0.22", "Узбекский", "49 МБ");
        add("vosk-model-small-ko-0.22", "Корейский", "82 МБ");
        add("vosk-model-small-cs-0.4-rhasspy", "Чешский", "44 МБ");
        add("vosk-model-small-gu-0.42", "Гуджарати", "100 МБ");
        add("vosk-model-small-tg-0.22", "Таджикский", "50 МБ");
        add("vosk-model-small-te-0.42", "Телугу", "58 МБ");
        add("vosk-model-small-ky-0.42", "Киргизский", "49 МБ");
        add("vosk-model-small-ka-0.42", "Грузинский", "45 МБ");
        add("vosk-model-small-ar-tn-0.1-linto", "Арабский (Тунис)", "158 МБ");
        add("vosk-model-br-0.8", "Бретонский", "70 МБ");
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(18);
        content.setPadding(pad, pad, pad, pad);
        scroll.addView(content);
        setContentView(scroll);

        TextView intro = new TextView(this);
        intro.setText("Распознавание выполняется на устройстве. После загрузки языковой модели интернет для расшифровки не нужен. Выберите модель, затем откройте аудиофайл или отправьте голосовое сообщение через меню «Поделиться» в Telegram.");
        intro.setTextSize(15);
        content.addView(intro, params());

        status = new TextView(this);
        status.setTextSize(14);
        status.setPadding(0, dp(12), 0, dp(8));
        content.addView(status, params());

        Button pick = new Button(this);
        pick.setText("Выбрать голосовое / аудиофайл");
        pick.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("audio/*");
            startActivityForResult(i, PICK_AUDIO);
        });
        content.addView(pick, params());

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        progress.setVisibility(View.GONE);
        content.addView(progress, params());

        TextView modelsTitle = new TextView(this);
        modelsTitle.setText("Языковые модели Vosk");
        modelsTitle.setTextSize(18);
        modelsTitle.setPadding(0, dp(18), 0, dp(8));
        content.addView(modelsTitle, params());

        for (ModelInfo model : catalog) {
            Button row = new Button(this);
            row.setAllCaps(false);
            updateModelButton(row, model);
            row.setOnClickListener(v -> downloadModel(model, row));
            content.addView(row, params());
        }

        result = new TextView(this);
        result.setTextSize(16);
        result.setTextIsSelectable(true);
        result.setPadding(0, dp(18), 0, dp(10));
        content.addView(result, params());
        Button copy = new Button(this);
        copy.setText("Скопировать распознанный текст");
        copy.setOnClickListener(v -> {
            String text = result.getText().toString();
            if (!text.isEmpty()) {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("Vosk transcription", text));
                Toast.makeText(this, "Текст скопирован", Toast.LENGTH_SHORT).show();
            }
        });
        content.addView(copy, params());
        refreshModelStatus();
    }

    private LinearLayout.LayoutParams params() {
        return new LinearLayout.LayoutParams(-1, -2);
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private File modelsDir() { return new File(getFilesDir(), "vosk-models"); }
    private File modelDir(ModelInfo info) { return new File(modelsDir(), info.id); }

    private void updateModelButton(Button button, ModelInfo info) {
        boolean installed = new File(modelDir(info), "conf").isDirectory()
                && new File(modelDir(info), "am").isDirectory();
        String selected = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_MODEL, "");
        button.setText(info.language + " · " + info.size + (installed ? " · Загружена" : " · Скачать")
                + (info.id.equals(selected) ? " · Выбрана" : ""));
    }

    private void refreshModelStatus() {
        String selected = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_MODEL, "");
        status.setText(selected.isEmpty() ? "Модель не выбрана. Сначала загрузите язык." : "Активная модель: " + selected);
        for (int i = 0; i < content.getChildCount(); i++) {
            View view = content.getChildAt(i);
            if (view instanceof Button) {
                Button button = (Button) view;
                for (ModelInfo info : catalog) {
                    if (button.getText().toString().startsWith(info.language + " ·")) updateModelButton(button, info);
                }
            }
        }
    }

    private void downloadModel(ModelInfo info, Button button) {
        File target = modelDir(info);
        if (new File(target, "conf").isDirectory() && new File(target, "am").isDirectory()) {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_MODEL, info.id).apply();
            refreshModelStatus();
            return;
        }
        progress.setVisibility(View.VISIBLE);
        status.setText("Загрузка модели: " + info.language + "…");
        EXECUTOR.execute(() -> {
            File zip = new File(getCacheDir(), info.id + ".zip");
            File temp = new File(modelsDir(), info.id + ".extracting");
            try {
                modelsDir().mkdirs();
                HttpURLConnection connection = (HttpURLConnection) new URL(info.url()).openConnection();
                connection.setConnectTimeout(20000);
                connection.setReadTimeout(60000);
                connection.setInstanceFollowRedirects(true);
                connection.connect();
                if (connection.getResponseCode() != 200) throw new IllegalStateException("HTTP " + connection.getResponseCode());
                try (InputStream in = new BufferedInputStream(connection.getInputStream());
                     FileOutputStream out = new FileOutputStream(zip)) {
                    byte[] buffer = new byte[64 * 1024];
                    int n;
                    while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
                } finally {
                    connection.disconnect();
                }
                deleteTree(temp);
                temp.mkdirs();
                unzipSafe(zip, temp);
                File modelRoot = findModelRoot(temp);
                if (modelRoot == null) throw new IllegalStateException("Архив не содержит структуру Vosk model");
                deleteTree(target);
                if (!modelRoot.renameTo(target)) {
                    copyTree(modelRoot, target);
                }
                if (!new File(target, "conf").isDirectory() || !new File(target, "am").isDirectory())
                    throw new IllegalStateException("Модель повреждена или несовместима");
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_MODEL, info.id).apply();
                zip.delete();
                deleteTree(temp);
                runOnUiThread(() -> {
                    progress.setVisibility(View.GONE);
                    status.setText("Модель готова: " + info.language + ". Теперь можно распознавать без интернета.");
                    refreshModelStatus();
                });
            } catch (Exception e) {
                deleteTree(temp);
                runOnUiThread(() -> {
                    progress.setVisibility(View.GONE);
                    status.setText("Не удалось загрузить модель: " + e.getMessage());
                });
            }
        });
    }

    private void unzipSafe(File zip, File destination) throws Exception {
        String root = destination.getCanonicalPath() + File.separator;
        try (ZipInputStream in = new ZipInputStream(new FileInputStream(zip))) {
            ZipEntry entry;
            byte[] buffer = new byte[32 * 1024];
            while ((entry = in.getNextEntry()) != null) {
                File outFile = new File(destination, entry.getName());
                if (!outFile.getCanonicalPath().startsWith(root)) throw new SecurityException("Unsafe archive entry");
                if (entry.isDirectory()) outFile.mkdirs();
                else {
                    File parent = outFile.getParentFile();
                    if (parent != null) parent.mkdirs();
                    try (FileOutputStream out = new FileOutputStream(outFile)) {
                        int n;
                        while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
                    }
                }
                in.closeEntry();
            }
        }
    }

    private File findModelRoot(File dir) {
        if (new File(dir, "conf").isDirectory() && new File(dir, "am").isDirectory()) return dir;
        File[] children = dir.listFiles();
        if (children != null) for (File child : children) if (child.isDirectory()) {
            File found = findModelRoot(child);
            if (found != null) return found;
        }
        return null;
    }

    private void copyTree(File from, File to) throws Exception {
        if (from.isDirectory()) {
            to.mkdirs();
            File[] files = from.listFiles();
            if (files != null) for (File file : files) copyTree(file, new File(to, file.getName()));
        } else {
            try (InputStream in = new FileInputStream(from); FileOutputStream out = new FileOutputStream(to)) {
                byte[] b = new byte[32768]; int n;
                while ((n = in.read(b)) != -1) out.write(b, 0, n);
            }
        }
    }

    private void deleteTree(File file) {
        if (file == null || !file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteTree(child);
        file.delete();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_AUDIO && resultCode == RESULT_OK && data != null && data.getData() != null) {
            transcribe(data.getData());
        }
    }

    public static boolean hasSelectedModel(Context context) {
        if (context == null) return false;
        String id = context.getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_MODEL, "");
        if (id.isEmpty()) return false;
        File model = new File(new File(context.getFilesDir(), "vosk-models"), id);
        return new File(model, "conf").isDirectory() && new File(model, "am").isDirectory();
    }

    public static void transcribeFile(Context context, String audioPath, java.util.function.BiConsumer<String, Exception> callback) {
        if (context == null || audioPath == null || audioPath.isEmpty()) {
            callback.accept(null, new IllegalArgumentException("Audio file is unavailable"));
            return;
        }
        String id = context.getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_MODEL, "");
        if (id.isEmpty()) {
            callback.accept(null, new IllegalStateException("Сначала загрузите языковую модель Vosk в настройках."));
            return;
        }
        File modelPath = new File(new File(context.getFilesDir(), "vosk-models"), id);
        if (!new File(modelPath, "conf").isDirectory() || !new File(modelPath, "am").isDirectory()) {
            callback.accept(null, new IllegalStateException("Выбранная модель Vosk не найдена. Загрузите её заново."));
            return;
        }
        EXECUTOR.execute(() -> {
            Model model = null;
            Recognizer recognizer = null;
            try {
                model = new Model(modelPath.getAbsolutePath());
                recognizer = new Recognizer(model, 16000.0f);
                StringBuilder transcript = new StringBuilder();
                decodeFileToRecognizer(audioPath, recognizer, transcript);
                JSONObject json = new JSONObject(recognizer.getFinalResult());
                appendText(transcript, json.optString("text", ""));
                String text = transcript.toString().trim();
                if (text.isEmpty()) callback.accept(null, new IllegalStateException("Речь не распознана."));
                else callback.accept(text, null);
            } catch (Exception e) {
                callback.accept(null, e);
            } finally {
                if (recognizer != null) recognizer.close();
                if (model != null) model.close();
            }
        });
    }

    private static void decodeFileToRecognizer(String path, Recognizer recognizer, StringBuilder transcript) throws Exception {
        MediaExtractor extractor = new MediaExtractor();
        MediaCodec decoder = null;
        try {
            extractor.setDataSource(path);
            int track = -1;
            MediaFormat format = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat f = extractor.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) { track = i; format = f; break; }
            }
            if (track < 0 || format == null) throw new IllegalArgumentException("В файле не найдена аудиодорожка");
            extractor.selectTrack(track);
            decoder = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
            decoder.configure(format, null, null, 0);
            decoder.start();
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inputDone = false, outputDone = false;
            int sampleRate = format.containsKey(MediaFormat.KEY_SAMPLE_RATE) ? format.getInteger(MediaFormat.KEY_SAMPLE_RATE) : 48000;
            int channels = format.containsKey(MediaFormat.KEY_CHANNEL_COUNT) ? format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : 1;
            while (!outputDone) {
                if (!inputDone) {
                    int inputIndex = decoder.dequeueInputBuffer(10000);
                    if (inputIndex >= 0) {
                        ByteBuffer input = decoder.getInputBuffer(inputIndex);
                        int size = extractor.readSampleData(input, 0);
                        if (size < 0) {
                            decoder.queueInputBuffer(inputIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        } else {
                            decoder.queueInputBuffer(inputIndex, 0, size, extractor.getSampleTime(), 0);
                            extractor.advance();
                        }
                    }
                }
                int outputIndex = decoder.dequeueOutputBuffer(info, 10000);
                if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat out = decoder.getOutputFormat();
                    if (out.containsKey(MediaFormat.KEY_SAMPLE_RATE)) sampleRate = out.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    if (out.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) channels = out.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                } else if (outputIndex >= 0) {
                    if (info.size > 0) {
                        ByteBuffer output = decoder.getOutputBuffer(outputIndex);
                        output.position(info.offset);
                        output.limit(info.offset + info.size);
                        byte[] pcm = new byte[info.size];
                        output.get(pcm);
                        feedPcm16k(pcm, sampleRate, channels, recognizer, transcript);
                    }
                    outputDone = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                    decoder.releaseOutputBuffer(outputIndex, false);
                }
            }
        } finally {
            if (decoder != null) {
                try { decoder.stop(); } catch (Exception ignored) {}
                decoder.release();
            }
            extractor.release();
        }
    }

    private void transcribe(Uri uri) {
        String modelId = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_MODEL, "");
        ModelInfo selected = null;
        for (ModelInfo info : catalog) if (info.id.equals(modelId)) selected = info;
        if (selected == null || !new File(modelDir(selected), "conf").isDirectory()) {
            new AlertDialog.Builder(this).setMessage("Сначала загрузите и выберите языковую модель Vosk.").setPositiveButton("OK", null).show();
            return;
        }
        final File modelPath = modelDir(selected);
        progress.setVisibility(View.VISIBLE);
        status.setText("Распознавание выполняется на устройстве…");
        result.setText("");
        EXECUTOR.execute(() -> {
            Model model = null;
            Recognizer recognizer = null;
            try {
                model = new Model(modelPath.getAbsolutePath());
                recognizer = new Recognizer(model, 16000.0f);
                StringBuilder transcript = new StringBuilder();
                decodeToRecognizer(uri, recognizer, transcript);
                JSONObject json = new JSONObject(recognizer.getFinalResult());
                appendText(transcript, json.optString("text", ""));
                String text = transcript.toString().trim();
                runOnUiThread(() -> {
                    progress.setVisibility(View.GONE);
                    status.setText(text.isEmpty() ? "Речь не распознана." : "Готово. Распознавание выполнено офлайн.");
                    result.setText(text);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progress.setVisibility(View.GONE);
                    status.setText("Ошибка распознавания: " + e.getMessage());
                });
            } finally {
                if (recognizer != null) recognizer.close();
                if (model != null) model.close();
            }
        });
    }

    private void decodeToRecognizer(Uri uri, Recognizer recognizer, StringBuilder transcript) throws Exception {
        MediaExtractor extractor = new MediaExtractor();
        MediaCodec decoder = null;
        try {
            extractor.setDataSource(this, uri, null);
            int track = -1;
            MediaFormat format = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat f = extractor.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) { track = i; format = f; break; }
            }
            if (track < 0 || format == null) throw new IllegalArgumentException("В файле не найдена аудиодорожка");
            extractor.selectTrack(track);
            String mime = format.getString(MediaFormat.KEY_MIME);
            decoder = MediaCodec.createDecoderByType(mime);
            decoder.configure(format, null, null, 0);
            decoder.start();
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inputDone = false, outputDone = false;
            int sampleRate = format.containsKey(MediaFormat.KEY_SAMPLE_RATE) ? format.getInteger(MediaFormat.KEY_SAMPLE_RATE) : 48000;
            int channels = format.containsKey(MediaFormat.KEY_CHANNEL_COUNT) ? format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : 1;
            while (!outputDone) {
                if (!inputDone) {
                    int inputIndex = decoder.dequeueInputBuffer(10000);
                    if (inputIndex >= 0) {
                        ByteBuffer input = decoder.getInputBuffer(inputIndex);
                        int size = extractor.readSampleData(input, 0);
                        if (size < 0) {
                            decoder.queueInputBuffer(inputIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        } else {
                            decoder.queueInputBuffer(inputIndex, 0, size, extractor.getSampleTime(), 0);
                            extractor.advance();
                        }
                    }
                }
                int outputIndex = decoder.dequeueOutputBuffer(info, 10000);
                if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat out = decoder.getOutputFormat();
                    if (out.containsKey(MediaFormat.KEY_SAMPLE_RATE)) sampleRate = out.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    if (out.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) channels = out.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                } else if (outputIndex >= 0) {
                    if (info.size > 0) {
                        ByteBuffer output = decoder.getOutputBuffer(outputIndex);
                        output.position(info.offset);
                        output.limit(info.offset + info.size);
                        byte[] pcm = new byte[info.size];
                        output.get(pcm);
                        feedPcm16k(pcm, sampleRate, channels, recognizer, transcript);
                    }
                    outputDone = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                    decoder.releaseOutputBuffer(outputIndex, false);
                }
            }
        } finally {
            if (decoder != null) {
                try { decoder.stop(); } catch (Exception ignored) {}
                decoder.release();
            }
            extractor.release();
        }
    }

    private static void feedPcm16k(byte[] pcm, int sampleRate, int channels, Recognizer recognizer, StringBuilder transcript) throws Exception {
        if (sampleRate <= 0 || channels <= 0) return;
        int frameBytes = channels * 2;
        int frames = pcm.length / frameBytes;
        if (frames == 0) return;
        double step = sampleRate / 16000.0;
        int outputFrames = Math.max(1, (int) (frames / step));
        ByteBuffer out = ByteBuffer.allocate(outputFrames * 2).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < outputFrames; i++) {
            int frame = Math.min(frames - 1, (int) (i * step));
            int sum = 0;
            for (int c = 0; c < channels; c++) {
                int offset = frame * frameBytes + c * 2;
                int sample = (short) ((pcm[offset] & 0xff) | (pcm[offset + 1] << 8));
                sum += sample;
            }
            out.putShort((short) (sum / channels));
        }
        if (recognizer.acceptWaveForm(out.array(), out.position())) {
            JSONObject json = new JSONObject(recognizer.getResult());
            appendText(transcript, json.optString("text", ""));
        }
    }

    private static void appendText(StringBuilder target, String value) {
        String clean = value == null ? "" : value.trim();
        if (clean.isEmpty()) return;
        if (target.length() > 0) target.append(' ');
        target.append(clean);
    }
}
