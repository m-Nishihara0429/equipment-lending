package io.github.mnishihara0429.equipmentlending.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * 指定された id のデータが見つからない。
 * {@code @ResponseStatus} により、コントローラーから投げられると 404 のエラー画面（error/404.html）になる。
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
