package com.github.zhgzhg.doncon.update;

import com.github.zhgzhg.doncon.DonCon;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.jar.Attributes;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Answers the way GitHub does.
 */
final class FakeGitHub implements AutoCloseable {
    private static final String PROJECT = "/zhgzhg/DonCon";

    private final HttpServer server;
    private String latest;
    private byte[] zip = {};
    private int status = 200;
    private int missingBytes;

    FakeGitHub() throws IOException {
        this.server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        this.server.createContext("/", this::answer);
        this.server.start();
    }

    String project() {
        return "http://localhost:" + this.server.getAddress().getPort() + PROJECT;
    }

    Releases releases() {
        return new Releases(project(), address -> null);
    }

    synchronized void release(final String version, final byte[] zip) {
        this.latest = version;
        this.zip = zip;
    }

    synchronized void failWith(final int status) {
        this.status = status;
    }

    synchronized void interruptDownloads(final int missingBytes) {
        this.missingBytes = missingBytes;
    }

    private synchronized void answer(final HttpExchange exchange) throws IOException {
        String releases = PROJECT + "/releases";
        String path = exchange.getRequestURI().getPath();
        String download = releases + "/download/" + this.latest + "/doncon-" + this.latest + "-dist.zip";

        if (this.status != 200) {
            exchange.sendResponseHeaders(this.status, -1);
        } else if (path.equals(releases + "/latest")) {
            redirect(exchange, this.latest != null ? releases + "/tag/" + this.latest : releases);
        } else if (path.equals(releases) || path.equals(releases + "/tag/" + this.latest)) {
            exchange.sendResponseHeaders(200, -1);
        } else if (path.equals(download)) {
            redirect(exchange, "/assets/1");
        } else if (path.equals("/assets/1")) {
            exchange.sendResponseHeaders(200, this.zip.length);
            exchange.getResponseBody().write(this.zip, 0, this.zip.length - this.missingBytes);
        } else {
            exchange.sendResponseHeaders(404, -1);
        }
        exchange.close();
    }

    private void redirect(final HttpExchange exchange, final String path) throws IOException {
        exchange.getResponseHeaders().add("Location", "http://localhost:" + this.server.getAddress().getPort() + path);
        exchange.sendResponseHeaders(302, -1);
    }

    @Override
    public void close() {
        this.server.stop(0);
    }

    /** The same content as release.yml packs */
    static byte[] releaseZip(final String jarVersion) throws IOException {
        return zip("DonCon/tool/doncon-" + jarVersion + "-with-deps.jar", jar(jarVersion, DonCon.class.getName()),
                "DonCon/README.md", "The new README".getBytes());
    }

    static byte[] jar(final String version, final String className) throws IOException {
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().put(Attributes.Name.IMPLEMENTATION_VERSION, version);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (JarOutputStream jar = new JarOutputStream(bytes, manifest)) {
            jar.putNextEntry(new ZipEntry(className.replace('.', '/') + ".class"));
            jar.closeEntry();
        }
        return bytes.toByteArray();
    }

    /**
     * @param namesAndContents alternating names and byte arrays
     */
    static byte[] zip(final Object... namesAndContents) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (int i = 0; i < namesAndContents.length; i += 2) {
                zip.putNextEntry(new ZipEntry((String) namesAndContents[i]));
                zip.write((byte[]) namesAndContents[i + 1]);
                zip.closeEntry();
            }
        }
        return bytes.toByteArray();
    }
}
