package com.cdip.producer.service;

import com.cdip.producer.persistence.FeedConfig;

/** Outcome of matching an inbound file's path against the feed registry (section 2). */
public sealed interface FeedMatchResult {

    /** The file's feed, found and active. */
    record Matched(FeedConfig feed) implements FeedMatchResult {
    }

    /** No feed's path_pattern matched; whole file to error/, reason FEED_UNKNOWN. */
    record Unknown() implements FeedMatchResult {
    }

    /** Two or more feeds matched with the same specificity; whole file to error/, reason FEED_AMBIGUOUS. */
    record Ambiguous() implements FeedMatchResult {
    }

    /** The best (most specific) match exists but is not active; whole file to error/, reason FEED_INACTIVE. */
    record Inactive(FeedConfig feed) implements FeedMatchResult {
    }
}
