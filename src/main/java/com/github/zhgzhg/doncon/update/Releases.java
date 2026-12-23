package com.github.zhgzhg.doncon.update;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * DonCon's releases on GitHub.
 */
final class Releases {
    private static final int TIMEOUT_MS = 10_000;
    private static final long MAX_DOWNLOAD_BYTES = 100L * 1024 * 1024;
    private static final Pattern RELEASE_PAGE = Pattern.compile("(https?://[^/]+/[^/]+/[^/]+/releases)/tag/([^/?#]+)");

    static final class Release {
        final String version;
        final String page;
        final String download;

        /**
         * @param releases the address of all releases
         */
        Release(final String releases, final String version) {
            this.version = version;
            this.page = releases + "/tag/" + version;
            // as .github/workflows/release.yml names it
            this.download = releases + "/download/" + version + "/doncon-" + version + "-dist.zip";
        }
    }

    private final String project;
    private final Function<URI, Proxy> proxies;

    /**
     * @param project the address of the project's page
     */
    Releases(final String project, final Function<URI, Proxy> proxies) {
        this.project = project;
        this.proxies = proxies;
    }

    String page() {
        return this.project + "/releases";
    }

    /**
     * GitHub redirects /releases/latest to the page of the latest release that isn't a pre-release. Unlike its API, that
     * isn't limited to a number of requests per hour.
     *
     * @return null if there are no releases yet
     */
    Release latest() throws IOException {
        HttpURLConnection connection = connect(page() + "/latest", "HEAD");
        try {
            Matcher release = RELEASE_PAGE.matcher(connection.getURL().toString());
            return release.matches() ? new Release(release.group(1), release.group(2)) : null;
        } finally {
            connection.disconnect();
        }
    }

    void download(final Release release, final Path file) throws IOException {
        HttpURLConnection connection = connect(release.download, "GET");
        try (InputStream in = connection.getInputStream()) {
            long expected = connection.getContentLengthLong();
            if (expected > MAX_DOWNLOAD_BYTES) throw new IOException("the download is suspiciously big");

            long actual = Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
            if (expected >= 0 && actual != expected) throw new IOException("the download was interrupted");
        } finally {
            connection.disconnect();
        }
    }

    /**
     * Follows the redirects, except for the ones from https to http.
     */
    private HttpURLConnection connect(final String address, final String method) throws IOException {
        URL url = new URL(address);
        Proxy proxy;
        try {
            proxy = this.proxies.apply(url.toURI());
        } catch (URISyntaxException e) {
            throw new IOException(e);
        }
        HttpURLConnection connection = (HttpURLConnection) (proxy != null ? url.openConnection(proxy) : url.openConnection());
        connection.setRequestMethod(method);
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        int status = connection.getResponseCode();
        if (status != HttpURLConnection.HTTP_OK) {
            connection.disconnect();
            throw new IOException(url.getHost() + " answered with status " + status);
        }
        return connection;
    }
}
