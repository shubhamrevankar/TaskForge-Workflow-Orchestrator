package com.taskforge.security;
public enum Permission { VIEW, DEFINE, TRIGGER, CANCEL, APPROVE, REPLAY, MANAGE_KEYS, MANAGE_SCHEDULES, MANAGE_MEMBERS, MANAGE_BILLING;
 public String authority(){return "PERM_"+name();}
}
