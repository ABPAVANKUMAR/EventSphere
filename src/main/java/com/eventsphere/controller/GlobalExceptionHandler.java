package com.eventsphere.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

import java.util.NoSuchElementException;

@ControllerAdvice
public class GlobalExceptionHandler {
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
}
