package com.github.ivanpost24.solidfuse.util;

import jnr.posix.util.Platform;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.awt.*;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

public final class Browser {

    private static final List<Function<String, String[]>> LINUX_BROWSER_CANDIDATES = List.of(
            uri -> new String[]{"xdg-open", uri},
            uri -> new String[]{"gio", "open", uri},
            uri -> new String[]{"gvfs-open", uri},
            uri -> new String[]{"gnome-open", uri},
            uri -> new String[]{"mate-open", uri},
            uri -> new String[]{"exo-open", uri},
            uri -> new String[]{"enlightenment_open", uri},
            uri -> new String[]{"gdbus", "call", "--session", "--dest", "org.freedesktop.portal.Desktop",
                    "--object-path", "/org/freedesktop/portal/desktop", "--method",
                    "org.freedesktop.portal.OpenURI.OpenURI", "", uri, "{}"},
            uri -> new String[]{"open", uri},
            uri -> new String[]{"rundll32", "url.dll,FileProtocolHandler", uri}
    );
    private static final String LINUX_DEFAULT_BROWSER_ENV =
            "x-www-browser:firefox:iceweasel:seamonkey:mozilla:epiphany:konqueror:chromium:chromium-browser:" +
                    "google-chrome:www-browser:links2:elinks:links:lynx:w3m";
    private static final Logger log = LogManager.getLogger(Browser.class);

    public static boolean open(URI uri) {
        Browser.log.debug("Opening {} in browser...", uri);
        if (Desktop.isDesktopSupported()) {
            Desktop desktop = Desktop.getDesktop();
            if (desktop.isSupported(Desktop.Action.BROWSE)) {
                try {
                    desktop.browse(uri);
                    return true;
                } catch (IOException _) {}
            }
        }
        Runtime rt = Runtime.getRuntime();
        try {
            int exitCode;
            if (Platform.IS_MAC) {
                exitCode = rt.exec(new String[]{"open", uri.toString()}).waitFor();
                return exitCode == 0;
            } else if (Platform.IS_WINDOWS) {
                exitCode = rt.exec(new String[]{"rundll32", "url.dll,FileProtocolHandler", uri.toString()}).waitFor();
                return exitCode == 0;
            } else {
                for (Function<String, String[]> candidate : LINUX_BROWSER_CANDIDATES) {
                    try {
                        exitCode = rt.exec(candidate.apply(uri.toString())).waitFor();
                        if (exitCode == 0) {
                            return true;
                        }
                    } catch (InterruptedException _) {}
                }
                String browsers = Objects.requireNonNullElse(System.getenv("BROWSER"), LINUX_DEFAULT_BROWSER_ENV);
                for (String browser : browsers.split(":")) {
                    try {
                        exitCode = rt.exec(new String[]{browser, uri.toString()}).waitFor();
                        if (exitCode == 0) {
                            return true;
                        }
                    } catch (InterruptedException _) {}
                }
                return false;
            }
        } catch (IOException | InterruptedException e) {
            return false;
        }
    }

    private Browser() {
        throw new UnsupportedOperationException("Browser is static only and cannot be instantiated");
    }

}
