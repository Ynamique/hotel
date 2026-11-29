package com.hotel.service;

/**
 * 业务异常：消息会直接展示给前端/用户，例如“房间尚未清洁，无法入住”。
 */
public class BizException extends RuntimeException {

    public BizException(String message) {
        super(message);
    }
}
