package com.sp.jackxu.spdata.bean;


import org.json.JSONObject;

import java.io.Serializable;

/**
 * Created by guangwei on 16/6/8.
 */
public interface JsonBean<T> extends Serializable{
    String toJSONString();
    JSONObject toJSONObject();
    T parseJSON(String jsonStr);
    T parseJSON(JSONObject jsonObject);
}
