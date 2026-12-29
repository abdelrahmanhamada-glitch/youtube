package com.legacy.tubelite;

import android.media.MediaPlayer;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Bundle;
import android.support.v7.app.AppCompatActivity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.MediaController;
import android.widget.TextView;
import android.widget.VideoView;

import org.json.JSONArray;
import org.json.JSONObject;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class PlayerActivity extends AppCompatActivity {
    public static final String EXTRA_VIDEO_ID = "VIDEO_ID";
    public static final String EXTRA_VIDEO_TITLE = "VIDEO_TITLE";

    private VideoView videoView;
    private TextView playerTitle;
    private LinearLayout loadingOverlay;
    private TextView loadingText;
    private LinearLayout errorOverlay;
    private TextView errorText;
    private Button toggleProxyBtn;

    private String videoId;
    private boolean useLocalRelay;
    private LocalStreamProxy streamProxy;
    private FetchStreamTask fetchTask;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);

        videoView = (VideoView) findViewById(R.id.videoView);
        playerTitle = (TextView) findViewById(R.id.playerTitle);
        loadingOverlay = (LinearLayout) findViewById(R.id.loadingOverlay);
        loadingText = (TextView) findViewById(R.id.loadingText);
        errorOverlay = (LinearLayout) findViewById(R.id.errorOverlay);
        errorText = (TextView) findViewById(R.id.errorText);
        Button retryBtn = (Button) findViewById(R.id.retryBtn);
        toggleProxyBtn = (Button) findViewById(R.id.toggleProxyBtn);

        videoId = getIntent().getStringExtra(EXTRA_VIDEO_ID);
        String title = getIntent().getStringExtra(EXTRA_VIDEO_TITLE);
        if (title != null && title.length() > 0) {
            playerTitle.setText(title);
        }

        useLocalRelay = AppConfig.isLocalHttpRelay(this);
        updateRelayButtonLabel();

        MediaController controller = new MediaController(this);
        controller.setAnchorView(videoView);
        videoView.setMediaController(controller);

        videoView.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override
            public void onPrepared(MediaPlayer mp) {
                loadingOverlay.setVisibility(View.GONE);
                errorOverlay.setVisibility(View.GONE);
                playerTitle.setVisibility(View.GONE);
                videoView.start();
            }
        });

        videoView.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override
            public boolean onError(MediaPlayer mp, int what, int extra) {
                showError("Playback failed (what=" + what + ", extra=" + extra + ").
"
                        + "On Android 4.2.2, try toggling the Local Relay or Invidious local=true in Settings.");
                return true;
            }
        });

        videoView.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    boolean visible = playerTitle.getVisibility() == View.VISIBLE;
                    playerTitle.setVisibility(visible ? View.GONE : View.VISIBLE);
                }
                return false;
            }
        });

        retryBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startPlayback();
            }
        });

        toggleProxyBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                useLocalRelay = !useLocalRelay;
                updateRelayButtonLabel();
                startPlayback();
            }
        });

        if (videoId == null || videoId.isEmpty()) {
            showError("Missing video ID.");
        } else {
            startPlayback();
        }
    }

    private void updateRelayButtonLabel() {
        toggleProxyBtn.setText(useLocalRelay ? "Play Direct" : "Use Local Relay");
    }

    private void startPlayback() {
        stopCurrent();
        errorOverlay.setVisibility(View.GONE);
        loadingOverlay.setVisibility(View.VISIBLE);
        loadingText.setText("Fetching 360p stream...");

        fetchTask = new FetchStreamTask(
                AppConfig.getApiUrl(this),
                AppConfig.getApiType(this),
                AppConfig.isInvidiousLocalProxy(this)
        );
        fetchTask.execute(videoId);
    }

    private void stopCurrent() {
        if (fetchTask != null) {
            fetchTask.cancel(true);
            fetchTask = null;
        }
        try {
            videoView.stopPlayback();
        } catch (Exception ignored) {
        }
        if (streamProxy != null) {
            streamProxy.stop();
            streamProxy = null;
        }
    }

    private void showError(String message) {
        loadingOverlay.setVisibility(View.GONE);
        errorText.setText(message);
        errorOverlay.setVisibility(View.VISIBLE);
    }

    @Override
    protected void onPause() {
        super.onPause();
        try {
            if (videoView.isPlaying()) {
                videoView.pause();
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onDestroy() {
        stopCurrent();
        super.onDestroy();
    }

    private class StreamResult {
        final String streamUrl;
        final String localPlaybackUrl;
        final String error;

        StreamResult(String streamUrl, String localPlaybackUrl, String error) {
            this.streamUrl = streamUrl;
            this.localPlaybackUrl = localPlaybackUrl;
            this.error = error;
        }
    }

    private class FetchStreamTask extends AsyncTask<String, Void, StreamResult> {
        private final String baseUrl;
        private final String apiType;
        private final boolean invidiousLocal;

        FetchStreamTask(String baseUrl, String apiType, boolean invidiousLocal) {
            this.baseUrl = baseUrl;
            this.apiType = apiType;
            this.invidiousLocal = invidiousLocal;
        }

        @Override
        protected StreamResult doInBackground(String... params) {
            String id = params[0];
            Response response = null;
            try {
                OkHttpClient client = HttpClientProvider.getClient(PlayerActivity.this);
                String apiUrl = AppConfig.TYPE_PIPED.equals(apiType)
                        ? baseUrl + "/streams/" + id
                        : baseUrl + "/api/v1/videos/" + id;

                Request req = new Request.Builder()
                        .url(apiUrl)
                        .header("User-Agent", "TubeLite/1.0 (Android 4.2.2)")
                        .build();
                response = client.newCall(req).execute();

                String streamUrl = null;
                if (response.isSuccessful() && response.body() != null) {
                    String body = response.body().string();
                    streamUrl = AppConfig.TYPE_PIPED.equals(apiType)
                            ? pickPipedMp4(body)
                            : pickInvidiousMp4(body, baseUrl, id, invidiousLocal);
                } else if (!AppConfig.TYPE_PIPED.equals(apiType) && invidiousLocal) {
                    // Fallback to Invidious latest_version proxy endpoint
                    streamUrl = baseUrl + "/latest_version?id=" + id + "&itag=18&local=true";
                } else {
                    return new StreamResult(null, null,
                            "Server returned HTTP " + response.code() + " while loading stream.");
                }

                if (streamUrl == null || streamUrl.isEmpty()) {
                    return new StreamResult(null, null,
                            "No playable muxed MP4 stream found for this video. "
                                    + "Try another server or enable Invidious local=true.");
                }

                if (useLocalRelay) {
                    LocalStreamProxy proxy = new LocalStreamProxy(client, streamUrl);
                    String localUrl = proxy.start();
                    streamProxy = proxy;
                    return new StreamResult(streamUrl, localUrl, null);
                }
                return new StreamResult(streamUrl, streamUrl, null);
            } catch (Exception e) {
                return new StreamResult(null, null, e.getClass().getSimpleName() + ": " + e.getMessage());
            } finally {
                if (response != null) {
                    response.close();
                }
            }
        }

        private String pickInvidiousMp4(String jsonText, String base, String id, boolean localProxy) throws Exception {
            JSONObject json = new JSONObject(jsonText);
            JSONArray streams = json.optJSONArray("formatStreams");
            String chosenUrl = null;
            if (streams != null && streams.length() > 0) {
                // Prefer itag 18 (360p MP4 H.264/AAC), ideal for Samsung SM-T111 (1GB RAM)
                for (int i = 0; i < streams.length(); i++) {
                    JSONObject s = streams.getJSONObject(i);
                    String itag = s.optString("itag", "");
                    String q = s.optString("qualityLabel", "");
                    String container = s.optString("container", "").toLowerCase();
                    String url = s.optString("url", "");
                    if (url.isEmpty()) {
                        continue;
                    }
                    if ("18".equals(itag) || (q.contains("360p") && container.contains("mp4"))) {
                        chosenUrl = url;
                        break;
                    }
                }
                if (chosenUrl == null) {
                    for (int i = 0; i < streams.length(); i++) {
                        JSONObject s = streams.getJSONObject(i);
                        String container = s.optString("container", "").toLowerCase();
                        String url = s.optString("url", "");
                        if (!url.isEmpty() && container.contains("mp4")) {
                            chosenUrl = url;
                            break;
                        }
                    }
                }
                if (chosenUrl == null) {
                    chosenUrl = streams.getJSONObject(0).optString("url", null);
                }
            }

            if (localProxy) {
                if (chosenUrl == null) {
                    return base + "/latest_version?id=" + id + "&itag=18&local=true";
                }
                if (chosenUrl.startsWith("/")) {
                    chosenUrl = base + chosenUrl;
                }
                if (!chosenUrl.contains("local=true")) {
                    chosenUrl = chosenUrl + (chosenUrl.contains("?") ? "&" : "?") + "local=true";
                }
            } else if (chosenUrl != null && chosenUrl.startsWith("/")) {
                chosenUrl = base + chosenUrl;
            }
            return chosenUrl;
        }

        private String pickPipedMp4(String jsonText) throws Exception {
            JSONObject json = new JSONObject(jsonText);
            JSONArray streams = json.optJSONArray("videoStreams");
            if (streams == null || streams.length() == 0) {
                return null;
            }
            String fallback = null;
            for (int i = 0; i < streams.length(); i++) {
                JSONObject s = streams.getJSONObject(i);
                boolean videoOnly = s.optBoolean("videoOnly", true);
                String format = s.optString("format", "").toUpperCase();
                String quality = s.optString("quality", "");
                String url = s.optString("url", "");
                if (videoOnly || url.isEmpty()) {
                    continue;
                }
                if (format.contains("MPEG_4") || format.contains("MP4")) {
                    if (quality.contains("360p")) {
                        return url;
                    }
                    if (fallback == null) {
                        fallback = url;
                    }
                }
            }
            return fallback;
        }

        @Override
        protected void onPostExecute(StreamResult result) {
            if (isCancelled()) {
                return;
            }
            if (result.error != null) {
                showError(result.error);
                return;
            }
            loadingText.setText("Buffering video...");
            videoView.setVideoURI(Uri.parse(result.localPlaybackUrl));
        }
    }
}
