package com.hotel.model;

/** 客房服务请求（打扫 / 送物），即管理员信箱里的内容。 */
public class ServiceRequest {

    public int id;
    public int roomId;
    public String roomNo;
    public String type;      // CLEAN(打扫) / DELIVERY(送物)
    public String content;   // 送物内容等备注
    public String status;    // PENDING(待处理) / DISPATCHED(已派单) / COMPLETED(已完成)
    public String createdAt;
    public String completedAt;
}
