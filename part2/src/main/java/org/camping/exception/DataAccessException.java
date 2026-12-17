package org.camping.exception;
public class DataAccessException extends RuntimeException {
    public DataAccessException(Throwable cause) { super("Ошибка базы данных: " + cause.getMessage(), cause); }
}
