package com.betterreads.book;

import java.time.OffsetDateTime;
import java.util.List;

import com.betterreads.booksource.MergedBook;
import com.betterreads.booksource.SourceAuthor;

/** Upserts books and authors from merged external sources under a row lock. */
public interface BookUpsertService {

    /** The series replaces the stored one only when Hardcover returned this book. An empty series keeps it. */
    Book upsertFromSource(MergedBook merged);

    Book applyVerified(long bookId, VerifiedMetadata metadata, int checkVersion);

    boolean deferMetadataCheck(long bookId, OffsetDateTime retryAt, int maxAttempts);

    Book applyCredits(long bookId, List<SourceAuthor> credits);
}
