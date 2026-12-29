package com.legacy.tubelite;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

import okhttp3.Call;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Tiny loopback-only (127.0.0.1) HTTP proxy that lets Android 4.2.2's native
 * MediaPlayer / VideoView play HTTPS streams using OkHttp's TLS 1.2 socket layer.
 * Forwards Range headers so seeking continues to work.
 */
public class LocalStreamProxy {
    private static final int BUFFER_SIZE = 16384;

    private final OkHttpClient client;
    private final String targetUrl;
    private ServerSocket serverSocket;
    private volatile boolean running;
    private int port;

    public LocalStreamProxy(OkHttpClient client, String targetUrl) {
        this.client = client;
        this.targetUrl = targetUrl;
    }

    public synchronized String start() throws IOException {
        if (running) {
            return getLocalUrl();
        }
        serverSocket = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"));
        port = serverSocket.getLocalPort();
        running = true;

        Thread acceptThread = new Thread(new Runnable() {
            @Override
            public void run() {
                acceptLoop();
            }
        }, "TubeLiteProxyAccept");
        acceptThread.setDaemon(true);
        acceptThread.start();

        return getLocalUrl();
    }

    public String getLocalUrl() {
        return "http://127.0.0.1:" + port + "/video.mp4";
    }

    public synchronized void stop() {
        running = false;
        closeQuietly(serverSocket);
        serverSocket = null;
    }

    private void acceptLoop() {
        while (running) {
            Socket socket = null;
            try {
                socket = serverSocket.accept();
                final Socket clientSocket = socket;
                Thread worker = new Thread(new Runnable() {
                    @Override
                    public void run() {
                        handleClient(clientSocket);
                    }
                }, "TubeLiteProxyWorker");
                worker.setDaemon(true);
                worker.start();
            } catch (IOException e) {
                if (running) {
                    closeQuietly(socket);
                }
                break;
            }
        }
    }

    private void handleClient(Socket socket) {
        BufferedReader reader = null;
        OutputStream out = null;
        Response response = null;
        InputStream bodyStream = null;
        Call call = null;
        try {
            socket.setSoTimeout(30000);
            reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), "UTF-8"));
            out = socket.getOutputStream();

            String requestLine = reader.readLine();
            if (requestLine == null || requestLine.isEmpty()) {
                return;
            }
            boolean isHead = requestLine.toUpperCase().startsWith("HEAD ");

            String rangeHeader = null;
            String line;
            while ((line = reader.readLine()) != null && line.length() > 0) {
                if (line.toLowerCase().startsWith("range:")) {
                    rangeHeader = line.substring(6).trim();
                }
            }

            Request.Builder reqBuilder = new Request.Builder()
                    .url(targetUrl)
                    .header("User-Agent", "TubeLite/1.0 (Android 4.2.2)");
            if (isHead) {
                reqBuilder.head();
            }
            if (rangeHeader != null && rangeHeader.length() > 0) {
                reqBuilder.header("Range", rangeHeader);
            }

            call = client.newCall(reqBuilder.build());
            response = call.execute();

            int code = response.code();
            String message = response.message();
            if (message == null || message.length() == 0) {
                message = (code == 206) ? "Partial Content" : "OK";
            }

            String contentType = response.header("Content-Type", "video/mp4");
            String contentLength = response.header("Content-Length");
            String contentRange = response.header("Content-Range");
            String acceptRanges = response.header("Accept-Ranges", "bytes");

            StringBuilder headers = new StringBuilder();
            headers.append("HTTP/1.0 ").append(code).append(" ").append(message).append("
");
            headers.append("Content-Type: ").append(contentType).append("
");
            headers.append("Accept-Ranges: ").append(acceptRanges).append("
");
            if (contentLength != null) {
                headers.append("Content-Length: ").append(contentLength).append("
");
            }
            if (contentRange != null) {
                headers.append("Content-Range: ").append(contentRange).append("
");
            }
            headers.append("Connection: close

");

            out.write(headers.toString().getBytes("UTF-8"));
            out.flush();

            if (!isHead && response.body() != null) {
                ResponseBody body = response.body();
                bodyStream = body.byteStream();
                byte[] buffer = new byte[BUFFER_SIZE];
                int read;
                while (running && (read = bodyStream.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                }
                out.flush();
            }
        } catch (IOException ignored) {
            // Client closed connection during seek/exit or upstream dropped.
        } finally {
            if (call != null) {
                call.cancel();
            }
            closeQuietly(bodyStream);
            closeQuietly(response);
            closeQuietly(out);
            closeQuietly(reader);
            closeQuietly(socket);
        }
    }

    private static void closeQuietly(Closeable c) {
        if (c != null) {
            try {
                c.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static void closeQuietly(Socket s) {
        if (s != null) {
            try {
                s.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static void closeQuietly(ServerSocket s) {
        if (s != null) {
            try {
                s.close();
            } catch (IOException ignored) {
            }
        }
    }
}
