package com.legacy.tubelite;

import android.content.Context;
import android.os.Build;

import java.security.KeyStore;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

import okhttp3.ConnectionSpec;
import okhttp3.OkHttpClient;
import okhttp3.TlsVersion;

public class HttpClientProvider {
    private static OkHttpClient cachedClient;
    private static boolean cachedLegacySsl;

    public static synchronized OkHttpClient getClient(Context ctx) {
        boolean legacySsl = AppConfig.isLegacySslEnabled(ctx);
        if (cachedClient != null && cachedLegacySsl == legacySsl) {
            return cachedClient;
        }

        OkHttpClient.Builder builder = new OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true);

        if (Build.VERSION.SDK_INT >= 16 && Build.VERSION.SDK_INT <= 21) {
            ConnectionSpec modernTls = new ConnectionSpec.Builder(ConnectionSpec.MODERN_TLS)
                    .tlsVersions(TlsVersion.TLS_1_2, TlsVersion.TLS_1_1, TlsVersion.TLS_1_0)
                    .build();
            builder.connectionSpecs(Arrays.asList(
                    modernTls,
                    ConnectionSpec.COMPATIBLE_TLS,
                    ConnectionSpec.CLEARTEXT
            ));
        }

        try {
            if (legacySsl) {
                X509TrustManager trustAllManager = new X509TrustManager() {
                    @Override
                    public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                    }

                    @Override
                    public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                    }

                    @Override
                    public X509Certificate[] getAcceptedIssuers() {
                        return new X509Certificate[0];
                    }
                };
                SSLContext sslContext = SSLContext.getInstance("TLS");
                sslContext.init(null, new TrustManager[] {trustAllManager}, new java.security.SecureRandom());
                SSLSocketFactory socketFactory = new Tls12SocketFactory(sslContext.getSocketFactory());
                builder.sslSocketFactory(socketFactory, trustAllManager);
                builder.hostnameVerifier(new HostnameVerifier() {
                    @Override
                    public boolean verify(String hostname, SSLSession session) {
                        return true;
                    }
                });
            } else if (Build.VERSION.SDK_INT >= 16 && Build.VERSION.SDK_INT <= 21) {
                TrustManagerFactory tmf = TrustManagerFactory.getInstance(
                        TrustManagerFactory.getDefaultAlgorithm());
                tmf.init((KeyStore) null);
                TrustManager[] trustManagers = tmf.getTrustManagers();
                if (trustManagers.length == 1 && trustManagers[0] instanceof X509TrustManager) {
                    X509TrustManager tm = (X509TrustManager) trustManagers[0];
                    SSLContext sslContext = SSLContext.getInstance("TLS");
                    sslContext.init(null, new TrustManager[] {tm}, null);
                    builder.sslSocketFactory(new Tls12SocketFactory(sslContext.getSocketFactory()), tm);
                }
            }
        } catch (Exception ignored) {
            // Fall back to OkHttp defaults if SSLContext setup fails on device.
        }

        cachedClient = builder.build();
        cachedLegacySsl = legacySsl;
        return cachedClient;
    }

    public static synchronized void invalidate() {
        cachedClient = null;
    }
}
