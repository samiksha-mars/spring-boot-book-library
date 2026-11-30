package com.example.booklibrary.service;

import com.example.booklibrary.dto.BookRequest;
import com.example.booklibrary.dto.BookResponse;
import com.example.booklibrary.exception.DuplicateIsbnException;
import com.example.booklibrary.model.Book;
import com.example.booklibrary.repository.BookRepository;
import java.util.List;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.ExampleMatcher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookService {

    private final BookRepository repository;

    public BookService(BookRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<BookResponse> search(String title, String author, Boolean available) {
        // Null probe fields are ignored, so only the filters that were supplied apply.
        Book probe = new Book();
        probe.setTitle(title);
        probe.setAuthor(author);
        ExampleMatcher matcher = ExampleMatcher.matching()
                .withIgnoreCase()
                .withStringMatcher(ExampleMatcher.StringMatcher.CONTAINING);
        if (available == null) {
            matcher = matcher.withIgnorePaths("available");
        } else {
            probe.setAvailable(available);
        }
        return repository.findAll(Example.of(probe, matcher)).stream().map(BookResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BookResponse findById(Long id) {
        return BookResponse.from(findBook(id));
    }

    @Transactional
    public BookResponse create(BookRequest request) {
        return applyAndSave(new Book(), request);
    }

    @Transactional
    public BookResponse update(Long id, BookRequest request) {
        return applyAndSave(findBook(id), request);
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(findBook(id));
    }

    private Book findBook(Long id) {
        return repository.findById(id).orElseThrow();
    }

    /** Copies the request onto {@code book} and saves it, rejecting an ISBN used by any other book. */
    private BookResponse applyAndSave(Book book, BookRequest request) {
        String isbn = normalizeIsbn(request.isbn());
        if (isbn != null && isIsbnTakenByAnotherBook(isbn, book.getId())) {
            throw new DuplicateIsbnException(isbn);
        }
        book.setTitle(request.title());
        book.setAuthor(request.author());
        book.setIsbn(isbn);
        book.setPublishedYear(request.publishedYear());
        book.setAvailable(Boolean.TRUE.equals(request.available()));
        return BookResponse.from(repository.save(book));
    }

    private boolean isIsbnTakenByAnotherBook(String isbn, Long bookId) {
        return bookId == null ? repository.existsByIsbn(isbn) : repository.existsByIsbnAndIdNot(isbn, bookId);
    }

    private static String normalizeIsbn(String isbn) {
        return isbn == null || isbn.isBlank() ? null : isbn.strip();
    }
}
