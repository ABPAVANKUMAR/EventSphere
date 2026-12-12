package com.eventsphere.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

import java.util.NoSuchElementException;

@ControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(IllegalArgumentException.class)
    public ModelAndView handleInvalidRequest(IllegalArgumentException exception) {
        ModelAndView response=new ModelAndView("error/400");
        response.setStatus(HttpStatus.BAD_REQUEST);
        response.addObject("message", exception.getMessage());
        return response;
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ModelAndView handleMissingResource() {
        ModelAndView response=new ModelAndView("error/404");
        response.setStatus(HttpStatus.NOT_FOUND);
        return response;
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ModelAndView handleAccessDenied(AccessDeniedException exception) {
        ModelAndView response=new ModelAndView("error/403");
        response.setStatus(HttpStatus.FORBIDDEN);
        response.addObject("message", exception.getMessage());
        return response;
    }

    @ExceptionHandler(Exception.class)
    public ModelAndView handleUnexpected(Exception exception) {
        log.error("Unhandled application error", exception);
        ModelAndView response=new ModelAndView("error/500");
        response.setStatus(HttpStatus.INTERNAL_SERVER_ERROR);
        return response;
    }
}
