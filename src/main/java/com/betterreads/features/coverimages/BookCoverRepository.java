package com.betterreads.features.coverimages;

import java.util.Optional;

import com.betterreads.book.Book;
import org.springframework.data.jpa.repository.JpaRepository;

/** Book cover reads. */
interface BookCoverRepository extends JpaRepository<Book, Long> {

    Optional<Book> findByDedupKey(String dedupKey);
}
