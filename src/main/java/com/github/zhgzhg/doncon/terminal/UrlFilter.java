package com.github.zhgzhg.doncon.terminal;

import com.jediterm.terminal.model.hyperlinks.HyperlinkFilter;
import com.jediterm.terminal.model.hyperlinks.LinkInfo;
import com.jediterm.terminal.model.hyperlinks.LinkResult;
import com.jediterm.terminal.model.hyperlinks.LinkResultItem;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Makes web addresses clickable. Deliberately not other kinds of links: any program can print them, and following e.g. a
 * file:// one could run something.
 */
public final class UrlFilter implements HyperlinkFilter {
    private static final Pattern URL = Pattern.compile("\\bhttps?://[-A-Za-z0-9+$&@#/%?=~_|!:,.;*()'\\[\\]]*[-A-Za-z0-9+$&@#/%=~_|]");

    private final Consumer<String> browser;

    public UrlFilter(final Consumer<String> browser) {
        this.browser = browser;
    }

    static boolean isWebAddress(final String text) {
        return text != null && URL.matcher(text).matches();
    }

    @Override
    public LinkResult apply(final String line) {
        if (line == null || !line.contains("://")) return null;

        List<LinkResultItem> links = new ArrayList<>();
        Matcher matcher = URL.matcher(line);
        while (matcher.find()) {
            String url = matcher.group();
            links.add(new LinkResultItem(matcher.start(), matcher.end(), new LinkInfo(() -> this.browser.accept(url))));
        }
        return links.isEmpty() ? null : new LinkResult(links);
    }
}
