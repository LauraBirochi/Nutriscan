package br.edu.scanner.data.local.db;

import androidx.room.TypeConverter;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.Collections;
import java.util.List;

import br.edu.scanner.model.Alerta;
import br.edu.scanner.model.Nutrientes;

/**
 * Conversores de tipo do Room para serializar e desserializar objetos complexos
 * (Nutrientes e List<Alerta>) em formato JSON utilizando a biblioteca Gson.
 */
public class Converters {

    private static final Gson gson = new Gson();

    @TypeConverter
    public static String fromNutrientes(Nutrientes nutrientes) {
        if (nutrientes == null) {
            return null;
        }
        return gson.toJson(nutrientes);
    }

    @TypeConverter
    public static Nutrientes toNutrientes(String json) {
        if (json == null || json.trim().isEmpty()) {
            return null;
        }
        return gson.fromJson(json, Nutrientes.class);
    }

    @TypeConverter
    public static String fromAlertasList(List<Alerta> alertas) {
        if (alertas == null) {
            return null;
        }
        return gson.toJson(alertas);
    }

    @TypeConverter
    public static List<Alerta> toAlertasList(String json) {
        if (json == null || json.trim().isEmpty()) {
            return Collections.emptyList();
        }
        Type listType = new TypeToken<List<Alerta>>() {}.getType();
        List<Alerta> result = gson.fromJson(json, listType);
        return result != null ? result : Collections.emptyList();
    }
}

