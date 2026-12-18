package ec.edu.espe.legalsync.utils;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.mongodb.MongoException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import ec.edu.espe.legalsync.exception.PersistenceException;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.bson.Document;
import org.bson.json.JsonMode;
import org.bson.json.JsonWriterSettings;

/**
 * Generic MongoDB Atlas repository implementing {@link DataPersistence}.
 * Reuses the configured {@link Gson} adapters ({@link UserTypeAdapter},
 * {@link LocalDateAdapter}, {@link LocalDateTimeAdapter}) to convert Java
 * domain entities to and from {@link Document} cleanly under JDK 24.
 *
 * @param <T> domain entity type stored in this MongoDB collection
 * @author CodeLex Team, ESPE
 */
public class MongoRepository<T> implements DataPersistence<T> {

    private static final JsonWriterSettings RELAXED_JSON =
            JsonWriterSettings.builder().outputMode(JsonMode.RELAXED).build();

    private final MongoConnectionManager connectionManager;
    private final String collectionName;
    private final Type entityType;
    private final Gson gson;

    public MongoRepository(MongoConnectionManager connectionManager, String collectionName,
            Type entityType, Gson gson) {
        this.connectionManager = connectionManager;
        this.collectionName = collectionName;
        this.entityType = entityType;
        this.gson = gson;
    }

    public String getCollectionName() {
        return collectionName;
    }

    @Override
    public void initializeStorage() throws PersistenceException {
        try {
            MongoDatabase database = connectionManager.getDatabase();
            boolean exists = false;
            for (String existingName : database.listCollectionNames()) {
                if (collectionName.equals(existingName)) {
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                database.createCollection(collectionName);
            }
        } catch (MongoException e) {
            throw new PersistenceException("ERR-MONGO-INIT",
                    "No se pudo inicializar la colección '" + collectionName + "' en MongoDB Atlas.", e);
        }
    }

    @Override
    public List<T> loadAll() throws PersistenceException {
        try {
            MongoCollection<Document> collection = getCollection();
            List<T> items = new ArrayList<>();
            for (Document bsonDoc : collection.find()) {
                T entity = toEntity(bsonDoc, entityType, gson);
                if (entity != null) {
                    items.add(entity);
                }
            }
            return items;
        } catch (MongoException | JsonParseException e) {
            throw new PersistenceException("ERR-MONGO-LOAD",
                    "Error al cargar los registros de la colección '" + collectionName + "' desde MongoDB Atlas.", e);
        }
    }

    @Override
    public void saveAll(List<T> items) throws PersistenceException {
        saveAllSanitized(items);
    }

    /**
     * Persists all entities after optionally stripping specified BSON fields
     * (such as {@code password} hashes in derived role sub-collections).
     *
     * @param items domain entities to persist
     * @param fieldsToRemove optional BSON field names to strip before insert
     * @throws PersistenceException if serialization or MongoDB write fails
     */
    public void saveAllSanitized(List<T> items, String... fieldsToRemove) throws PersistenceException {
        try {
            initializeStorage();
            List<T> safeItems = (items != null) ? items : Collections.emptyList();
            List<Document> bsonDocs = new ArrayList<>(safeItems.size());
            for (T item : safeItems) {
                if (item != null) {
                    Document doc = toBsonDocument(item, entityType, gson);
                    if (fieldsToRemove != null) {
                        for (String field : fieldsToRemove) {
                            if (field != null && !field.isEmpty()) {
                                doc.remove(field);
                            }
                        }
                    }
                    bsonDocs.add(doc);
                }
            }

            MongoCollection<Document> collection = getCollection();
            collection.deleteMany(new Document());
            if (!bsonDocs.isEmpty()) {
                collection.insertMany(bsonDocs);
            }
        } catch (MongoException | JsonParseException e) {
            throw new PersistenceException("ERR-MONGO-SAVE",
                    "Error al guardar los registros en la colección '" + collectionName + "' de MongoDB Atlas.", e);
        }
    }

    /**
     * Creates a unique ascending index on {@code fieldName} if possible,
     * ignoring index conflicts on legacy clusters so startup remains safe.
     *
     * @param fieldName indexed BSON field name
     */
    public void ensureUniqueIndex(String fieldName) {
        if (fieldName == null || fieldName.isBlank()) {
            return;
        }
        try {
            getCollection().createIndex(Indexes.ascending(fieldName), new IndexOptions().unique(true));
        } catch (MongoException | PersistenceException ignored) {
            // Preserve compatibility with pre-existing datasets containing legacy duplicates
        }
    }

    public long countDocuments() throws PersistenceException {
        try {
            return getCollection().countDocuments();
        } catch (MongoException e) {
            throw new PersistenceException("ERR-MONGO-COUNT",
                    "Error al contar documentos en la colección '" + collectionName + "'.", e);
        }
    }

    public boolean deleteOneByField(String fieldName, Object fieldValue) throws PersistenceException {
        try {
            MongoCollection<Document> collection = getCollection();
            return collection.deleteOne(new Document(fieldName, fieldValue)).getDeletedCount() > 0;
        } catch (MongoException e) {
            throw new PersistenceException("ERR-MONGO-DELETE",
                    "Error al eliminar el documento en la colección '" + collectionName + "' de MongoDB Atlas.", e);
        }
    }

    public static <E> Document toBsonDocument(E entity, Type entityType, Gson gson) {
        String json = gson.toJson(entity, entityType);
        return Document.parse(json);
    }

    public static <E> E toEntity(Document bsonDoc, Type entityType, Gson gson) {
        if (bsonDoc == null) {
            return null;
        }
        Document cleanCopy = new Document(bsonDoc);
        cleanCopy.remove("_id");
        String json = cleanCopy.toJson(RELAXED_JSON);
        return gson.fromJson(json, entityType);
    }

    private MongoCollection<Document> getCollection() throws PersistenceException {
        return connectionManager.getDatabase().getCollection(collectionName);
    }
}
