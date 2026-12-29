package com.legacy.tubelite;

import android.content.DialogInterface;
import android.content.Intent;
import android.os.AsyncTask;
import android.os.Bundle;
import android.support.v7.app.AlertDialog;
import android.support.v7.app.AppCompatActivity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class MainActivity extends AppCompatActivity {

    private EditText searchInput;
    private TextView statusText;
    private TextView emptyText;
    private ProgressBar loadingBar;
    private ListView resultsList;

    private final List<VideoItem> items = new ArrayList<VideoItem>();
    private VideoAdapter adapter;
    private SearchTask activeSearch;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        searchInput = (EditText) findViewById(R.id.searchInput);
        Button searchBtn = (Button) findViewById(R.id.searchBtn);
        statusText = (TextView) findViewById(R.id.statusText);
        emptyText = (TextView) findViewById(R.id.emptyText);
        loadingBar = (ProgressBar) findViewById(R.id.loadingBar);
        resultsList = (ListView) findViewById(R.id.resultsList);

        adapter = new VideoAdapter();
        resultsList.setAdapter(adapter);
        updateStatusBar();

        searchBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runSearch();
            }
        });

        searchInput.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH
                        || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                        && event.getAction() == KeyEvent.ACTION_DOWN)) {
                    runSearch();
                    return true;
                }
                return false;
            }
        });

        resultsList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < items.size()) {
                    VideoItem item = items.get(position);
                    Intent intent = new Intent(MainActivity.this, PlayerActivity.class);
                    intent.putExtra(PlayerActivity.EXTRA_VIDEO_ID, item.videoId);
                    intent.putExtra(PlayerActivity.EXTRA_VIDEO_TITLE, item.title);
                    startActivity(intent);
                }
            }
        });
    }

    @Override
    protected void onDestroy() {
        if (activeSearch != null) {
            activeSearch.cancel(true);
        }
        super.onDestroy();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_settings) {
            showSettingsDialog();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void updateStatusBar() {
        String typeLabel = AppConfig.TYPE_PIPED.equals(AppConfig.getApiType(this)) ? "Piped" : "Invidious";
        String sslLabel = AppConfig.isLegacySslEnabled(this) ? " | Legacy SSL ON" : "";
        statusText.setText(typeLabel + ": " + AppConfig.getApiUrl(this) + sslLabel);
    }

    private void hideKeyboard() {
        View view = getCurrentFocus();
        if (view != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
            }
        }
    }

    private void runSearch() {
        String query = searchInput.getText().toString().trim();
        if (query.isEmpty()) {
            Toast.makeText(this, "Enter a search query first.", Toast.LENGTH_SHORT).show();
            return;
        }
        hideKeyboard();
        if (activeSearch != null) {
            activeSearch.cancel(true);
        }
        activeSearch = new SearchTask(
                AppConfig.getApiUrl(this),
                AppConfig.getApiType(this)
        );
        activeSearch.execute(query);
    }

    private void showSettingsDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_settings, null);
        final RadioButton radioInvidious = (RadioButton) dialogView.findViewById(R.id.radioInvidious);
        final RadioButton radioPiped = (RadioButton) dialogView.findViewById(R.id.radioPiped);
        final EditText apiUrlInput = (EditText) dialogView.findViewById(R.id.apiUrlInput);
        final CheckBox chkInvidiousLocal = (CheckBox) dialogView.findViewById(R.id.chkInvidiousLocal);
        final CheckBox chkLocalRelay = (CheckBox) dialogView.findViewById(R.id.chkLocalRelay);
        final CheckBox chkLegacySsl = (CheckBox) dialogView.findViewById(R.id.chkLegacySsl);

        if (AppConfig.TYPE_PIPED.equals(AppConfig.getApiType(this))) {
            radioPiped.setChecked(true);
        } else {
            radioInvidious.setChecked(true);
        }
        apiUrlInput.setText(AppConfig.getApiUrl(this));
        chkInvidiousLocal.setChecked(AppConfig.isInvidiousLocalProxy(this));
        chkLocalRelay.setChecked(AppConfig.isLocalHttpRelay(this));
        chkLegacySsl.setChecked(AppConfig.isLegacySslEnabled(this));

        new AlertDialog.Builder(this)
                .setTitle("TubeLite Settings")
                .setView(dialogView)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        AppConfig.setApiType(MainActivity.this,
                                radioPiped.isChecked() ? AppConfig.TYPE_PIPED : AppConfig.TYPE_INVIDIOUS);
                        AppConfig.setApiUrl(MainActivity.this, apiUrlInput.getText().toString());
                        AppConfig.setInvidiousLocalProxy(MainActivity.this, chkInvidiousLocal.isChecked());
                        AppConfig.setLocalHttpRelay(MainActivity.this, chkLocalRelay.isChecked());
                        AppConfig.setLegacySslEnabled(MainActivity.this, chkLegacySsl.isChecked());
                        HttpClientProvider.invalidate();
                        updateStatusBar();
                        Toast.makeText(MainActivity.this, "Settings saved.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private class SearchResult {
        final List<VideoItem> videos;
        final String error;

        SearchResult(List<VideoItem> videos, String error) {
            this.videos = videos;
            this.error = error;
        }
    }

    private class SearchTask extends AsyncTask<String, Void, SearchResult> {
        private final String baseUrl;
        private final String apiType;

        SearchTask(String baseUrl, String apiType) {
            this.baseUrl = baseUrl;
            this.apiType = apiType;
        }

        @Override
        protected void onPreExecute() {
            loadingBar.setVisibility(View.VISIBLE);
            emptyText.setVisibility(View.GONE);
        }

        @Override
        protected SearchResult doInBackground(String... params) {
            Response response = null;
            try {
                String encoded = URLEncoder.encode(params[0], "UTF-8");
                String url = AppConfig.TYPE_PIPED.equals(apiType)
                        ? baseUrl + "/search?q=" + encoded + "&filter=videos"
                        : baseUrl + "/api/v1/search?q=" + encoded + "&type=video";

                OkHttpClient client = HttpClientProvider.getClient(MainActivity.this);
                Request request = new Request.Builder()
                        .url(url)
                        .header("User-Agent", "TubeLite/1.0 (Android 4.2.2)")
                        .build();
                response = client.newCall(request).execute();

                if (!response.isSuccessful()) {
                    return new SearchResult(null, "Server returned HTTP " + response.code()
                            + ". Try another instance in Settings.");
                }
                if (response.body() == null) {
                    return new SearchResult(null, "Empty response from server.");
                }

                String body = response.body().string();
                List<VideoItem> parsed = AppConfig.TYPE_PIPED.equals(apiType)
                        ? parsePiped(body)
                        : parseInvidious(body);
                return new SearchResult(parsed, null);
            } catch (Exception e) {
                String msg = e.getClass().getSimpleName() + ": " + e.getMessage();
                return new SearchResult(null, msg);
            } finally {
                if (response != null) {
                    response.close();
                }
            }
        }

        private List<VideoItem> parseInvidious(String jsonText) throws Exception {
            List<VideoItem> list = new ArrayList<VideoItem>();
            JSONArray array = new JSONArray(jsonText);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                String videoId = obj.optString("videoId", "");
                if (videoId.isEmpty()) {
                    continue;
                }
                String title = obj.optString("title", "(No title)");
                String author = obj.optString("author", "");
                long lengthSeconds = obj.optLong("lengthSeconds", 0);
                list.add(new VideoItem(videoId, title, author, lengthSeconds));
            }
            return list;
        }

        private List<VideoItem> parsePiped(String jsonText) throws Exception {
            List<VideoItem> list = new ArrayList<VideoItem>();
            JSONObject root = new JSONObject(jsonText);
            JSONArray array = root.optJSONArray("items");
            if (array == null) {
                return list;
            }
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                String url = obj.optString("url", "");
                String videoId = extractVideoIdFromPipedUrl(url);
                if (videoId.isEmpty()) {
                    continue;
                }
                String title = obj.optString("title", "(No title)");
                String author = obj.optString("uploaderName", "");
                long duration = obj.optLong("duration", 0);
                list.add(new VideoItem(videoId, title, author, duration));
            }
            return list;
        }

        private String extractVideoIdFromPipedUrl(String url) {
            int idx = url.indexOf("v=");
            if (idx < 0) {
                return "";
            }
            String part = url.substring(idx + 2);
            int amp = part.indexOf('&');
            return amp >= 0 ? part.substring(0, amp) : part;
        }

        @Override
        protected void onPostExecute(SearchResult result) {
            loadingBar.setVisibility(View.GONE);
            if (result.error != null) {
                emptyText.setText("Search failed:
" + result.error
                        + "

Tip: Tap Settings to switch server URL or enable Legacy SSL compatibility.");
                emptyText.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
                Toast.makeText(MainActivity.this, "Search failed: " + result.error, Toast.LENGTH_LONG).show();
                return;
            }
            items.clear();
            if (result.videos != null) {
                items.addAll(result.videos);
            }
            adapter.notifyDataSetChanged();
            if (items.isEmpty()) {
                emptyText.setText("No videos found.");
                emptyText.setVisibility(View.VISIBLE);
            } else {
                emptyText.setVisibility(View.GONE);
                resultsList.setSelection(0);
            }
        }
    }

    private class VideoAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public Object getItem(int position) {
            return items.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            ViewHolder holder;
            if (convertView == null) {
                convertView = LayoutInflater.from(MainActivity.this).inflate(R.layout.item_video, parent, false);
                holder = new ViewHolder();
                holder.title = (TextView) convertView.findViewById(R.id.videoTitle);
                holder.meta = (TextView) convertView.findViewById(R.id.videoMeta);
                convertView.setTag(holder);
            } else {
                holder = (ViewHolder) convertView.getTag();
            }

            VideoItem item = items.get(position);
            holder.title.setText(item.title);
            String duration = item.getFormattedDuration();
            if (!duration.isEmpty() && !item.author.isEmpty()) {
                holder.meta.setText(item.author + "  •  " + duration);
            } else if (!item.author.isEmpty()) {
                holder.meta.setText(item.author);
            } else {
                holder.meta.setText(duration);
            }
            return convertView;
        }
    }

    private static class ViewHolder {
        TextView title;
        TextView meta;
    }
}
