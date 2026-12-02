package generics;

import exceptions.DatabaseOperationException;
import java.util.List;

public interface GenericDAO<T, ID> {
    void create(T entity) throws DatabaseOperationException;
    T findById(ID id) throws DatabaseOperationException;
    List<T> findAll() throws DatabaseOperationException;
    void update(T entity) throws DatabaseOperationException;
    void delete(ID id) throws DatabaseOperationException;
}

