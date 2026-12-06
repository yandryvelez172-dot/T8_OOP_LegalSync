package ec.edu.espe.legalsync.utils;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;
import ec.edu.espe.legalsync.exception.ValidationException;
import ec.edu.espe.legalsync.model.Lawyer;
import ec.edu.espe.legalsync.model.LegalAssistant;
import ec.edu.espe.legalsync.model.Role;
import ec.edu.espe.legalsync.model.Secretary;
import ec.edu.espe.legalsync.model.User;
import java.lang.reflect.Type;

/**
 * Polymorphic Gson adapter for the abstract {@link User} hierarchy.
 * Dispatches deserialization to {@link Lawyer}, {@link LegalAssistant}, or
 * {@link Secretary} based on the persisted {@code role} attribute without
 * relying on unsafe reflection under JDK 24.
 *
 * @author CodeLex Team, ESPE
 */
public class UserTypeAdapter implements JsonSerializer<User>, JsonDeserializer<User> {

    @Override
    public JsonElement serialize(User src, Type typeOfSrc, JsonSerializationContext context) {
        if (src == null) {
            return JsonNull.INSTANCE;
        }
        JsonObject obj = new JsonObject();
        obj.addProperty("userId", src.getUserId());
        obj.addProperty("name", safeString(src.getName()));
        obj.addProperty("email", safeString(src.getEmail()));
        obj.addProperty("password", safeString(src.getPassword()));
        obj.addProperty("role", src.getRole() != null ? src.getRole().name() : Role.JUNIOR_LAWYER.name());
        obj.addProperty("active", src.isActive());

        if (src instanceof Lawyer lawyer) {
            obj.addProperty("position", safeString(lawyer.getPosition()));
            obj.addProperty("licenseNumber", safeString(lawyer.getLicenseNumber()));
        } else if (src instanceof LegalAssistant assistant) {
            obj.addProperty("judicialUnit", safeString(assistant.getJudicialUnit()));
        } else if (src instanceof Secretary secretary) {
            obj.addProperty("officeArea", safeString(secretary.getOfficeArea()));
        }
        return obj;
    }

    @Override
    public User deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context)
            throws JsonParseException {
        if (json == null || json.isJsonNull()) {
            return null;
        }
        if (!json.isJsonObject()) {
            throw new JsonParseException("Se esperaba un objeto JSON para deserializar User.");
        }

        JsonObject obj = json.getAsJsonObject();
        int userId = getIntOrDefault(obj, "userId", 0);
        String name = getStringOrDefault(obj, "name", "");
        String email = getStringOrDefault(obj, "email", "");
        String password = getStringOrDefault(obj, "password", "");
        boolean active = getBooleanOrDefault(obj, "active", true);
        Role role = parseRole(getStringOrDefault(obj, "role", Role.ASSOCIATE_LAWYER.name()));

        if (role == Role.LEGAL_ASSISTANT) {
            String judicialUnit = getStringOrDefault(obj, "judicialUnit", "");
            return new LegalAssistant(userId, name, email, password, active, judicialUnit);
        }
        if (role == Role.SECRETARY) {
            String officeArea = getStringOrDefault(obj, "officeArea", "");
            return new Secretary(userId, name, email, password, active, officeArea);
        }

        String position = getStringOrDefault(obj, "position", role.getDisplayName());
        String licenseNumber = getStringOrDefault(obj, "licenseNumber", "");
        return new Lawyer(userId, name, email, password, role, active, position, licenseNumber);
    }

    private static Role parseRole(String rawRole) throws JsonParseException {
        try {
            return Role.fromString(rawRole);
        } catch (ValidationException e) {
            throw new JsonParseException("Rol inválido al deserializar usuario: " + rawRole, e);
        }
    }

    private static String safeString(String value) {
        return (value != null) ? value : "";
    }

    private static String getStringOrDefault(JsonObject obj, String key, String defaultValue) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) {
            return defaultValue;
        }
        return el.getAsString();
    }

    private static int getIntOrDefault(JsonObject obj, String key, int defaultValue) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) {
            return defaultValue;
        }
        return el.getAsInt();
    }

    private static boolean getBooleanOrDefault(JsonObject obj, String key, boolean defaultValue) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) {
            return defaultValue;
        }
        return el.getAsBoolean();
    }
}
