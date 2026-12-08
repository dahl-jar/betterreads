package com.betterreads.features.coverimages;

import java.util.Optional;
import java.util.Set;

import com.betterreads.images.CoverVersion;
import com.betterreads.images.Image;
import com.betterreads.images.ImageStore;
import com.betterreads.pendingbook.PendingBook;
import com.betterreads.pendingbook.PendingBookRepository;
import com.betterreads.pendingbook.PendingBookStatus;
import org.springframework.stereotype.Service;

/** Loads a book's cover bytes from object storage. */
@Service
class CoverImageService {

    private static final String KEY_PREFIX = "covers/";

    private static final Set<String> MERGED = Set.of(PendingBookStatus.PROMOTED, PendingBookStatus.DUPLICATE);

    private final BookCoverRepository books;

    private final PendingBookRepository pendingBooks;

    private final CoverBlockRepository blocks;

    private final ImageStore imageStore;

    CoverImageService(
        final BookCoverRepository books,
        final PendingBookRepository pendingBooks,
        final CoverBlockRepository blocks,
        final ImageStore imageStore
    ) {
        this.books = books;
        this.pendingBooks = pendingBooks;
        this.blocks = blocks;
        this.imageStore = imageStore;
    }

    static String objectKey(final String dedupKey, final String coverUrl) {
        return KEY_PREFIX + dedupKey + "/" + CoverVersion.of(coverUrl);
    }

    /** The object key comes from the current cover URL, so a changed cover resolves to its new object. */
    public Optional<Image> loadCover(final String key) {
        return sourceCoverUrl(key)
            .filter(url -> !url.isBlank() && !blocks.isBlocked(url))
            .flatMap(url -> imageStore.get(objectKey(key, url)));
    }

    private Optional<String> sourceCoverUrl(final String key) {
        return books.findByDedupKey(key)
            .map(book -> Optional.ofNullable(book.getCoverUrl()))
            .orElseGet(() -> pendingBooks.findByDedupKey(key)
                .filter(seed -> !MERGED.contains(seed.getStatus()))
                .map(PendingBook::getCoverUrl));
    }
}
