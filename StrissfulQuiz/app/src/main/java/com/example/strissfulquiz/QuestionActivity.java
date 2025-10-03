package com.example.strissfulquiz;

import android.Manifest;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Environment;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;
import android.util.Size;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import com.hoho.android.usbserial.driver.UsbSerialDriver;
import com.hoho.android.usbserial.driver.UsbSerialPort;
import com.hoho.android.usbserial.driver.UsbSerialProber;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class QuestionActivity extends AppCompatActivity {
    private static final String TAG = "QuestionActivity";
    private VideoView videoView;
    private TextView timerText;
    private Button btnA, btnB, btnC, btnD, btnReplay,btnNextQ;
    private SurfaceView surfaceView;
    private SurfaceHolder surfaceHolder;
    private CountDownTimer countDownTimer;
    private CameraDevice cameraDevice;
    private CameraCaptureSession cameraCaptureSession;
    private MediaRecorder mediaRecorder;

    private String userName;
    private String questionId = "q1";
    private String selectedAnswer = "none";
    private boolean isRecording = false;
    private Size videoSize;
    private String cameraId;
    private HandlerThread backgroundThread;
    private Handler backgroundHandler;
    private File videoFile;
    private File GSRFile;
    boolean surfaceReady = false;
    int frontCameraId = -1;
    private static int videoIndex = 0;
    private static List<Integer> videoResources;
    private static List<String>  questionIds;

    private boolean reading = false;

    private static final String ACTION_USB_PERMISSION = "com.example.gsrserialapp.USB_PERMISSION";
    private UsbManager usbManager;
    private UsbSerialPort port;
    private FileWriter fileWriter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_question);


        surfaceView = findViewById(R.id.surfaceView);
        surfaceHolder = surfaceView.getHolder();
        surfaceHolder.addCallback(new SurfaceHolder.Callback() {
            @Override
            public void surfaceCreated(SurfaceHolder holder) {
                Log.d("Surface", "Surface created");
                // Start recording here if needed, or mark as ready
                surfaceReady = true;
            }

            @Override
            public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {}

            @Override
            public void surfaceDestroyed(SurfaceHolder holder) {
                Log.d("Surface", "Surface destroyed");
                surfaceReady = false;
            }
        });
        videoView = findViewById(R.id.videoView);
        btnA = findViewById(R.id.btnA);
        btnB = findViewById(R.id.btnB);
        btnC = findViewById(R.id.btnC);
        btnD = findViewById(R.id.btnD);
        timerText = findViewById(R.id.timerText);
        btnReplay = findViewById(R.id.btnReplay);
        btnNextQ = findViewById(R.id.btnNextQ);
        if (videoResources == null) {
            videoResources = getVideoResourceIds(); // Load video list once
        }

        if (questionIds == null) {
            questionIds = getRawVideoNames();
        }

        Log.d(TAG, "Current Index: " + videoIndex);
        int videoResId = videoResources.get(videoIndex);
        Uri videoUri = Uri.parse("android.resource://" + getPackageName() + "/" + videoResId); // place video in res/raw
        videoView.setVideoURI(videoUri);
        userName = getIntent().getStringExtra("userName");
        videoView.setOnCompletionListener(mp -> {
            if (surfaceReady && (!isRecording)) {
                openCamera();
                connectToSerialDevice();
                startTimer();

            } else {
                Toast.makeText(this, "Surface not ready", Toast.LENGTH_SHORT).show();
            }
        });
        videoView.start();

        btnReplay.setOnClickListener(v -> videoView.start());


        View.OnClickListener nextQListener = v ->{
            videoIndex++;
            if (videoIndex < videoResources.size()) {
                // Restart activity
                Intent intent = getIntent();
                finish();
                startActivity(intent);
            } else {
                // All videos played, return to main activity
                videoIndex = 0; // Reset
                Intent intent = new Intent(QuestionActivity.this, NavigationActivity.class);
                finish();
                startActivity(intent);
            }
        };
        btnNextQ.setOnClickListener(nextQListener);

        View.OnClickListener answerListener = v -> {
            Button clicked = (Button) v;
            selectedAnswer = clicked.getText().toString();
            stopRecordingAndSave(selectedAnswer);
            reading = false;
            try {
//                File newFile = new File(videoFile.getParent(), userName + "_" + questionId + "_" + selectedAnswer + ".txt");
//                fileWriter = new FileWriter(newFile, true);
                if (port != null) port.close();
                if (fileWriter != null) fileWriter.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
            unregisterReceiver(usbReceiver);
        };

        btnA.setOnClickListener(answerListener);
        btnB.setOnClickListener(answerListener);
        btnC.setOnClickListener(answerListener);
        btnD.setOnClickListener(answerListener);
        usbManager = (UsbManager) getSystemService(Context.USB_SERVICE);
//        setupFileWriter();

        // Register USB permission receiver
        IntentFilter filter = new IntentFilter(ACTION_USB_PERMISSION);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            registerReceiver(usbReceiver, filter,RECEIVER_EXPORTED);
        }
        // Assume userName and questionId are passed via Intent
        startBackgroundThread();


    }

    // ---------- Camera2 Setup ----------
    private void openCamera() {
        try {
            CameraManager manager = (CameraManager) getSystemService(Context.CAMERA_SERVICE);

            // Find front camera
            for (String id : manager.getCameraIdList()) {
                CameraCharacteristics chars = manager.getCameraCharacteristics(id);
                Integer facing = chars.get(CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_FRONT) {
                    cameraId = id;

                    StreamConfigurationMap map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
                    videoSize = chooseVideoSize(map.getOutputSizes(MediaRecorder.class));
                    break;
                }
            }

            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{
                        Manifest.permission.CAMERA,
                        Manifest.permission.RECORD_AUDIO,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                }, 101);
                return;
            }

            CameraManager camManager = (CameraManager) getSystemService(CAMERA_SERVICE);
            camManager.openCamera(cameraId, stateCallback, backgroundHandler);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // Reflectively gets all R.raw.* resources starting with "video_"
    private List<Integer> getVideoResourceIds() {
        List<Integer> resources = new ArrayList<>();
        Field[] fields = R.raw.class.getFields();

        for (Field field : fields) {
            String name = field.getName();
            if (name.startsWith("video_")) {
                try {
                    int resId = field.getInt(null);
                    resources.add(resId);

                } catch (IllegalAccessException e) {
                    e.printStackTrace();
                }
            }
        }

        // Optional: sort to maintain order like video_1, video_2
        Collections.sort(resources);
        return resources;
    }

    private List<String> getRawVideoNames() {
        List<String> videoNames = new ArrayList<>();

        Field[] fields = R.raw.class.getFields();
        for (Field field : fields) {
            String name = field.getName(); // This is the filename without extension
            if (name.startsWith("video_")) { // Optional filter
                Log.d(TAG, "Found video name: " + name);
                videoNames.add(name);
            }
        }
        Collections.sort(videoNames);
        return videoNames;
    }

    private void startTimer() {
        countDownTimer = new CountDownTimer(10000, 1000) {
            int secondsLeft = 30;

            @Override
            public void onTick(long millisUntilFinished) {
                secondsLeft--;
                timerText.setText("Time Left: " + secondsLeft);
            }

            @Override
            public void onFinish() {
                if (selectedAnswer.equals("none")) {
                    selectedAnswer = "timeout";
                    stopRecordingAndSave(selectedAnswer);
                }
            }
        };
        countDownTimer.start();
    }

    private Size chooseVideoSize(Size[] choices) {
        for (Size size : choices) {
            if (size.getWidth() == size.getHeight() * 4 / 3) return size;
        }
        return choices[0];
    }

    private final CameraDevice.StateCallback stateCallback = new CameraDevice.StateCallback() {
        @Override public void onOpened(@NonNull CameraDevice camera) {
            cameraDevice = camera;
            try {
                setupMediaRecorder();
                startCaptureSession();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        @Override public void onDisconnected(@NonNull CameraDevice camera) {
            camera.close(); cameraDevice = null;
        }

        @Override public void onError(@NonNull CameraDevice camera, int error) {
            camera.close(); cameraDevice = null;
        }
    };

    private void startCaptureSession() throws CameraAccessException {
        Surface previewSurface = surfaceHolder.getSurface();
        Surface recordSurface = mediaRecorder.getSurface();

        final CaptureRequest.Builder builder = cameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_RECORD);
        builder.addTarget(previewSurface);
        builder.addTarget(recordSurface);

        cameraDevice.createCaptureSession(Arrays.asList(previewSurface, recordSurface),
                new CameraCaptureSession.StateCallback() {
                    @Override public void onConfigured(@NonNull CameraCaptureSession session) {
                        cameraCaptureSession = session;
                        try {
                            session.setRepeatingRequest(builder.build(), null, backgroundHandler);
                            mediaRecorder.start();
                            isRecording = true;
                            Log.d(TAG, "Recording started");
                        } catch (CameraAccessException e) {
                            e.printStackTrace();
                        }
                    }

                    @Override public void onConfigureFailed(@NonNull CameraCaptureSession session) {
                        Toast.makeText(QuestionActivity.this, "Failed to start camera session", Toast.LENGTH_SHORT).show();
                    }
                }, backgroundHandler);
    }

    private void setupMediaRecorder() throws IOException {
        if (mediaRecorder == null)
            mediaRecorder = new MediaRecorder();

        mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
        mediaRecorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);
        mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);

        File outDir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "MyAppVideos");
        if (!outDir.exists()) outDir.mkdirs();
        questionId = questionIds.get(videoIndex).split("_")[1];
        videoFile = new File(outDir, userName + "_" + questionId + "_answer_pending.mp4");
        mediaRecorder.setOutputFile(videoFile.getAbsolutePath());

        mediaRecorder.setVideoEncodingBitRate(10000000);
        mediaRecorder.setVideoFrameRate(30);
        mediaRecorder.setVideoSize(videoSize.getWidth(), videoSize.getHeight());

        mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        mediaRecorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
        mediaRecorder.setOrientationHint(270);  // adjust for device rotation

        mediaRecorder.prepare();
    }

    private void stopRecordingAndSave(String answerChoice) {
        try {
            if (!isRecording) return;

            isRecording = false;

            cameraCaptureSession.stopRepeating();
            cameraCaptureSession.abortCaptures();

            mediaRecorder.stop();
            mediaRecorder.reset();
            mediaRecorder.release();
            mediaRecorder = null;

            if (cameraCaptureSession != null) cameraCaptureSession.close();
            if (cameraDevice != null) cameraDevice.close();

            // Rename file
            File newFile = new File(videoFile.getParent(), userName + "_" + questionId + "_" + answerChoice + ".mp4");
            boolean renamed = videoFile.renameTo(newFile);
            Log.d(TAG, "Video saved: " + renamed);
            if (countDownTimer != null) countDownTimer.cancel();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ---------- Thread Management ----------
    private void startBackgroundThread() {
        backgroundThread = new HandlerThread("CameraBG");
        backgroundThread.start();
        backgroundHandler = new Handler(backgroundThread.getLooper());
    }

    private void stopBackgroundThread() {
        if (backgroundThread != null) {
            backgroundThread.quitSafely();
            try {
                backgroundThread.join();
                backgroundThread = null;
                backgroundHandler = null;
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
    }

    //-----------Serial Management-----------

    private void connectToSerialDevice() {
        List<UsbSerialDriver> availableDrivers = UsbSerialProber.getDefaultProber().findAllDrivers(usbManager);
        if (availableDrivers.isEmpty()) {
            Toast.makeText(this, "No USB device found", Toast.LENGTH_SHORT).show();
            return;
        }
        setupFileWriter();
        UsbSerialDriver driver = availableDrivers.get(0);
        UsbDevice device = driver.getDevice();

        PendingIntent permissionIntent = PendingIntent.getBroadcast(this, 0, new Intent(ACTION_USB_PERMISSION), PendingIntent.FLAG_IMMUTABLE);
        usbManager.requestPermission(device, permissionIntent);
    }

    private final BroadcastReceiver usbReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (ACTION_USB_PERMISSION.equals(intent.getAction())) {
                synchronized (this) {
                    UsbDevice device = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE);
                    if (intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)) {
                        openSerialPort(device);
                    } else {
                        Toast.makeText(context, "Permission denied", Toast.LENGTH_SHORT).show();
                    }
                }
            }
        }
    };

    private void openSerialPort(UsbDevice device) {
        List<UsbSerialDriver> drivers = UsbSerialProber.getDefaultProber().findAllDrivers(usbManager);
        UsbSerialDriver driver = drivers.get(0);
        port = driver.getPorts().get(0);

        try {
            port.open(usbManager.openDevice(driver.getDevice()));
            port.setParameters(115200, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE);

            reading = true;
            readDataThread();
            Toast.makeText(this, "Connected to ESP32", Toast.LENGTH_SHORT).show();

        } catch (IOException e) {
            Toast.makeText(this, "Error opening port: " + e.getMessage(), Toast.LENGTH_LONG).show();
            e.printStackTrace();
        }
    }

    private void readDataThread() {
        new Thread(() -> {
            byte[] buffer = new byte[64];
            StringBuilder lineBuffer = new StringBuilder();

            while (reading) {
                try {
                    int len = port.read(buffer, 1000);
                    if (len > 0) {
                        String data = new String(buffer, 0, len, StandardCharsets.UTF_8);
                        lineBuffer.append(data);

                        int newlineIndex;
                        while ((newlineIndex = lineBuffer.indexOf("\n")) != -1) {
                            String line = lineBuffer.substring(0, newlineIndex).trim();
                            lineBuffer.delete(0, newlineIndex + 1);
                            handleDataLine(line);
                        }
                    }
                } catch (IOException e) {
                    e.printStackTrace();
                    break;
                }
            }
        }).start();
    }

    private void handleDataLine(String line) {
        try {
            fileWriter.write(line + "\n");
            fileWriter.flush();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void setupFileWriter() {
        String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        String fileName = "GSR_" + timestamp + questionId + "_answer_pending.txt";
        File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "MyAppGSRData");
        GSRFile= new File(dir, fileName);

        try {
            fileWriter = new FileWriter(GSRFile, true);
        } catch (IOException e) {
            Log.d(TAG, "Failed to create file because");
            e.printStackTrace();
            Toast.makeText(this, "Failed to create file", Toast.LENGTH_SHORT).show();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        startBackgroundThread();
    }

    @Override protected void onPause() {
        super.onPause();
    }

    @Override
    protected void onDestroy() {

        super.onDestroy();
    }
}
