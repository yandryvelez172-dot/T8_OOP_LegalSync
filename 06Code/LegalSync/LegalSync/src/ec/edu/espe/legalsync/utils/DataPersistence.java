package ec.edu.espe.legalsync.utils;

import ec.edu.espe.legalsync.exception.PersistenceException;
import java.util.List;

/**
 * Generic persistence contract decoupling domain services from the underlying
 * storage technology (JSON files today, MongoDB or SQL in future iterations).
 *
 * @param <T> domain entity type managed by this repository
 * @author CodeLex Team, ESPE
 */
public interface DataPersistence<T> {

    /**
     * Ensures the underlying storage structure exists and is in a valid state.
     *
     * @throws PersistenceException if storage initialization fails
     */
    void initializeStorage() throws PersistenceException;

    /**
     * Loads all persisted entities from storage.
     *
     * @return mutable list of loaded entities (never null)
     * @throws PersistenceException if reading or deserialization fails
     */
    List<T> loadAll() throws PersistenceException;

    /**
     * Persists the complete collection of entities to storage.
     *
     * @param items collection to persist (null is treated as an empty list)
     * @throws PersistenceException if serialization or writing fails
     */
    void saveAll(List<T> items) throws PersistenceException;
}
