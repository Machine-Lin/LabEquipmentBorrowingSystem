package com.example.labequipmentborrowingsystem.common.result;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class R<T> {

    public static final int SUCCESS_CODE = 0;

    private int code;
    private String message;
    private T data;

    private R(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> R<T> ok() {
        return new R<>(SUCCESS_CODE, "success", null);
    }

    public static <T> R<T> ok(T data) {
        return new R<>(SUCCESS_CODE, "success", data);
    }

    public static <T> R<T> fail(int code, String message) {
        return new R<>(code, message, null);
    }
}