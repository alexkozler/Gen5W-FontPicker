package com.fontpicker.app;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.Socket;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/** Reads from the font servers. Not on the main thread. */
final class Net {
    static final String LIST = "https://api.fontsource.org/v1/fonts?subsets=latin";
    static final String CSS = "https://fonts.googleapis.com/css?family=";
    private static final String GREETING = "https://fonts.gstatic.com/generate_204"; // an empty answer
    private static final Pattern FACE = Pattern.compile(
            "font-family: '([^']+)'.*?font-weight: (\\d+).*?url\\((https://fonts\\.gstatic\\.com/[^)]+)\\)", Pattern.DOTALL);

    private static SSLSocketFactory factory;

    private Net() {}

    /** The server's answer was not what it should be. */
    static final class BadReply extends IOException {
        BadReply(String s) {
            super(s);
        }
    }

    static byte[] get(String url, int max) throws IOException {
        HttpsURLConnection h = (HttpsURLConnection) new URL(url).openConnection();
        h.setSSLSocketFactory(factory());
        h.setConnectTimeout(8000); // (for each address the server has)
        h.setReadTimeout(15000);
        h.setRequestProperty("User-Agent", "FontPicker"); // (one Google does not know gets TrueType files, which 4.4 can read)
        InputStream in = null;
        try {
            int code = h.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_NO_CONTENT) throw new BadReply("HTTP " + code);
            in = h.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(8192, Math.min(max, h.getContentLength())));
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) {
                out.write(buf, 0, n);
                if (out.size() > max) throw new BadReply("too large");
            }
            return out.toByteArray();
        } finally {
            // read to its end the connection is kept for the next request, otherwise it goes
            if (in != null) in.close();
            else h.disconnect();
        }
    }

    /** Has a connection to the font files' server ready for the next request there. */
    static void greet() {
        try {
            get(GREETING, 1);
        } catch (IOException e) {
            // that request will say so
        }
    }

    /** The font files a style sheet of Google's names: "family weight" to address. */
    static Map<String, String> faces(String cssUrl) throws IOException {
        Matcher m = FACE.matcher(new String(get(cssUrl, 1 << 20), "UTF-8"));
        Map<String, String> r = new HashMap<>();
        while (m.find()) r.put(m.group(1) + " " + m.group(2), m.group(3));
        if (r.isEmpty()) throw new BadReply("no font files");
        return r;
    }

    static String encode(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    /** For the screen. */
    static String why(Context c, IOException e) {
        if (e instanceof SSLException) return c.getString(R.string.err_secure);
        if (e instanceof UnknownHostException || e instanceof SocketException || e instanceof SocketTimeoutException)
            return c.getString(R.string.err_offline);
        return c.getString(R.string.err_server, e.getMessage());
    }

    private static synchronized SSLSocketFactory factory() throws IOException {
        if (factory == null) {
            try {
                SSLContext x = SSLContext.getInstance("TLSv1.2");
                x.init(null, null, null);
                factory = new Tls12(x.getSocketFactory());
            } catch (java.security.GeneralSecurityException e) {
                throw new SSLException(e);
            }
        }
        return factory;
    }

    /** Android 4.4 has TLS 1.2 but leaves it off. */
    private static final class Tls12 extends SSLSocketFactory {
        private final SSLSocketFactory f;

        Tls12(SSLSocketFactory f) {
            this.f = f;
        }

        private static Socket on(Socket s) {
            ((SSLSocket) s).setEnabledProtocols(new String[] {"TLSv1.2"});
            return s;
        }

        @Override
        public String[] getDefaultCipherSuites() {
            return f.getDefaultCipherSuites();
        }

        @Override
        public String[] getSupportedCipherSuites() {
            return f.getSupportedCipherSuites();
        }

        @Override
        public Socket createSocket(Socket s, String host, int port, boolean close) throws IOException {
            return on(f.createSocket(s, host, port, close));
        }

        @Override
        public Socket createSocket(String host, int port) throws IOException {
            return on(f.createSocket(host, port));
        }

        @Override
        public Socket createSocket(String host, int port, InetAddress from, int fromPort) throws IOException {
            return on(f.createSocket(host, port, from, fromPort));
        }

        @Override
        public Socket createSocket(InetAddress host, int port) throws IOException {
            return on(f.createSocket(host, port));
        }

        @Override
        public Socket createSocket(InetAddress host, int port, InetAddress from, int fromPort) throws IOException {
            return on(f.createSocket(host, port, from, fromPort));
        }
    }
}
