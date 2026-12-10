package com.cdip.producer.service;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.util.AntPathMatcher;

import com.cdip.producer.persistence.FeedConfig;
import com.cdip.producer.persistence.FeedConfigRepository;

import jakarta.annotation.PostConstruct;

/**
 * Matches an inbound file's path against the feed registry (section 2), replacing the old
 * per-client-folder special case: a feed's {@code path_pattern} (e.g. {@code "DEMO/**}{@code /*.hl7"})
 * now does what a hard-coded client folder used to.
 * <p>
 * Feeds are cached in memory and refreshed on a timer, since every poll of the inbound directory
 * would otherwise hit the database.
 */
@Service
public class FeedResolver {

    private static final Logger log = LoggerFactory.getLogger(FeedResolver.class);
    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    private final FeedConfigRepository repository;
    private final AtomicReference<List<FeedConfig>> cache = new AtomicReference<>(List.of());

    public FeedResolver(FeedConfigRepository repository) {
        this.repository = repository;
    }

    @PostConstruct
    @Scheduled(fixedDelayString = "${cdip.feed-config.refresh-interval:15s}")
    public void refresh() {
        try {
            List<FeedConfig> feeds = repository.findAll();
            cache.set(feeds);
            log.debug("Loaded {} feed_config row(s)", feeds.size());
        } catch (RuntimeException e) {
            log.warn("Could not refresh feed_config; keeping the previous {} cached row(s)", cache.get().size(), e);
        }
    }

    /**
     * @param relativePath the inbound file's path relative to the inbound root, e.g.
     *                     {@code "DEMO/adt_batch.hl7"} or {@code "adt_batch.hl7"}
     */
    public FeedMatchResult resolve(String relativePath) {
        String normalized = relativePath.replace('\\', '/');

        List<FeedConfig> matches = cache.get().stream()
                .filter(feed -> PATH_MATCHER.match(feed.getPathPattern(), normalized))
                .toList();
        matches = sortBySpecificity(matches, normalized);

        if (matches.isEmpty()) {
            return new FeedMatchResult.Unknown();
        }
        if (matches.size() > 1) {
            Comparator<String> comparator = PATH_MATCHER.getPatternComparator(normalized);
            if (comparator.compare(matches.get(0).getPathPattern(), matches.get(1).getPathPattern()) == 0) {
                return new FeedMatchResult.Ambiguous();
            }
        }

        FeedConfig best = matches.get(0);
        return best.isActive() ? new FeedMatchResult.Matched(best) : new FeedMatchResult.Inactive(best);
    }

    private static List<FeedConfig> sortBySpecificity(List<FeedConfig> matches, String path) {
        Comparator<String> comparator = PATH_MATCHER.getPatternComparator(path);
        return matches.stream()
                .sorted((a, b) -> comparator.compare(a.getPathPattern(), b.getPathPattern()))
                .toList();
    }
}
