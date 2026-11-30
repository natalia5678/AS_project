package org.example.protocol;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import lombok.experimental.UtilityClass;

@UtilityClass
public class JsonCodec {

    private final Gson GSON = new Gson();

    public String toJson(Object payload) {
        return GSON.toJson(payload);
    }

    public <T> T fromJson(String json, Class<T> type) {
        if (json == null || json.isBlank()) {
            throw new JsonParseException("empty message");
        }
        T value = GSON.fromJson(json, type);
        if (value == null) {
            throw new JsonParseException("content is null");
        }
        return value;
    }
}
