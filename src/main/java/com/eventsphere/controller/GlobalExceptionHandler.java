package com.eventsphere.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.ModelAndView;

import java.util.NoSuchElementException;

@ControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static String path(HttpServletRequest request) {
        return request == null ? "unknown" : request.getMethod() + " " + request.getRequestURI();
    }

    private static ModelAndView view(String name, HttpStatus status, String message) {
        ModelAndView response = new ModelAndView(name);
        response.setStatus(status);
        if (message != null && !message.isBlank()) {
            response.addObject("message", message);
        }
        return response;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ModelAndView handleInvalidRequest(IllegalArgumentException exception, HttpServletRequest request) {
        log.warn("Bad request at {}: {}", path(request), exception.getMessage());
        return view("error/400", HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class})
    public ModelAndView handleBadRequest(Exception exception, HttpServletRequest request) {
        log.warn("Malformed request at {}: {}", path(request), exception.getMessage());
        return view("error/400", HttpStatus.BAD_REQUEST, "The request could not be processed. Please check your input and try again.");
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ModelAndView handleMissingResource(NoSuchElementException exception, HttpServletRequest request) {
        log.warn("Resource not found at {}: {}", path(request), exception.getMessage());
        return view("error/404", HttpStatus.NOT_FOUND, null);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ModelAndView handleAccessDenied(AccessDeniedException exception, HttpServletRequest request) {
        log.warn("Access denied at {}: {}", path(request), exception.getMessage());
        return view("error/403", HttpStatus.FORBIDDEN, exception.getMessage());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ModelAndView handleMethodNotSupported(HttpRequestMethodNotSupportedException exception,
                                                 HttpServletRequest request) {
        log.warn("Method not allowed at {}: {}", path(request), exception.getMessage());
        return view("error/405", HttpStatus.METHOD_NOT_ALLOWED, null);
    }

    @ExceptionHandler(Exception.class)
    public ModelAndView handleUnexpected(Exception exception, HttpServletRequest request) {
        log.error("Unhandled application error at {}", path(request), exception);
        return view("error/500", HttpStatus.INTERNAL_SERVER_ERROR,
                "Something went wrong on our side. Please try again shortly.");
    }
}
