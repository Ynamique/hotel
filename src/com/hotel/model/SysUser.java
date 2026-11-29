package com.hotel.model;

/** 系统用户（管理员） */
public class SysUser {

    public int id;
    public String username;
    public String passwordHash;
    public String realName;
    public String role; // ADMIN / FRONT_DESK
}
