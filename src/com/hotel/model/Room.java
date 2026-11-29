package com.hotel.model;

import java.math.BigDecimal;

/**
 * 房间视图：合并了房型信息 + 在住信息，前端一次查询即可渲染整个房态图。
 * 房态由三个正交字段表达：status(占用) / cleanStatus(清洁) / maintenance(维修)。
 */
public class Room {

    public int id;
    public String roomNo;
    public int typeId;
    public int floor;
    public String status;       // FREE / RESERVED / OCCUPIED / MAINTENANCE
    public String cleanStatus;  // CLEAN / DIRTY / CLEANING
    public int maintenance;     // 0 正常 / 1 维修中
    public int dnd;             // 0 正常 / 1 免打扰

    public String typeName;
    public String bedType;
    public BigDecimal basePrice;

    public Integer checkinId;         // 在住单 id，空闲为 null
    public String guestName;          // 在住客人，空闲为 null
    public String expectedCheckOut;   // 预离时间（yyyy-MM-dd HH:mm），空闲为 null

    public Integer bookingId;         // 预定单 id，未预订为 null
    public String bookChannel;        // 预定渠道（美团/携程/…），未预订为 null
    public String bookGuestName;      // 预定客人姓名，未预订为 null
    public String bookIdCard;         // 预定客人身份证，未预订为 null
    public String bookPhone;          // 预定客人手机号，未预订为 null
    public String bookCheckInDate;    // 预抵时间（yyyy-MM-dd HH:mm），未预订为 null
    public String bookExpectedCheckOut; // 预定预离时间（yyyy-MM-dd HH:mm），未预订为 null

    /** 给前端渲染用的颜色分类 key */
    public String colorKey() {
        if (maintenance == 1) {
            return "MAINTENANCE";
        }
        if ("OCCUPIED".equals(status)) {
            return "OCCUPIED";
        }
        if ("RESERVED".equals(status)) {
            return "RESERVED";
        }
        if ("DIRTY".equals(cleanStatus) || "CLEANING".equals(cleanStatus)) {
            return "DIRTY";
        }
        return "CLEAN";
    }
}
