package com.biit.persistence.utils;

/*-
 * #%L
 * Form Based Generic Persistence Manager
 * %%
 * Copyright (C) 2014 - 2025 BiiT Sourcing Solutions S.L.
 * %%
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 * #L%
 */

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

public class EditableLazyList<T> extends LazyList<T> {
    private static final long serialVersionUID = -6355280347802892380L;

    private final List<T> addedElements;
    private final List<T> updatedElements;
    private final List<T> removedElements;
    private final HashMap<T, Integer> elementPositions;

    public EditableLazyList(OrdedEntityProvider<T> entityProvider, int pageSize, int maxPages) {
        this(entityProvider, entityProvider, entityProvider, pageSize, maxPages);
    }

    public EditableLazyList(OrdedEntityProvider<T> orderedPageProvider, PagingProvider<T> pageProvider,
                            com.biit.persistence.utils.LazyList.CountProvider countProvider, int pageSize, int maxPages) {
        super(orderedPageProvider, pageProvider, countProvider, pageSize, maxPages);
        addedElements = new ArrayList<>();
        updatedElements = new ArrayList<>();
        removedElements = new ArrayList<>();
        elementPositions = new HashMap<>();
    }

    @Override
    public boolean add(T item) {
        final boolean result = addedElements.add(item);
        if (!result) {
            return false;
        }
        elementPositions.clear();
        return true;
    }

    @SuppressWarnings("unchecked")
    @Override
    public boolean remove(Object item) {
        if (addedElements.contains(item)) {
            addedElements.remove(item);
        } else {
            if (updatedElements.contains(item)) {
                updatedElements.remove(item);
            }
            removedElements.add((T) item);
        }
        elementPositions.clear();
        return true;
    }

    public boolean update(T item) {
        if (addedElements.contains(item)) {
            addedElements.remove(item);
            addedElements.add(item);
            return true;
        } else if (updatedElements.contains(item)) {
            updatedElements.remove(item);
            updatedElements.add(item);
            return true;
        } else if (removedElements.contains(item)) {
            return false;
        } else if (super.contains(item)) {
            removedElements.add(item);
            return true;
        } else {
            return false;
        }
    }

    @Override
    public boolean contains(Object o) {
        if (addedElements.contains(o) || updatedElements.contains(o)) {
            return true;
        } else if (removedElements.contains(o)) {
            return false;
        } else {
            return super.contains(o);
        }
    }

    @Override
    public void clearCache() {
        elementPositions.clear();
        super.clearCache();
    }

    @Override
    public int size() {
        return super.size() + addedElements.size() - removedElements.size();
    }

    @Override
    public int indexOf(Object o) {
        final Iterator<T> itr = iterator();
        int index = 0;
        while (itr.hasNext()) {
            if (Objects.equals(itr.next(), o)) {
                return index;
            }
            index++;
        }
        return -1;
    }

    @Override
    public T get(int index) {
        if (index < 0 || index >= size()) {
            throw new IndexOutOfBoundsException();
        }

        int i = 0;
        int iDb = 0;
        int iAdded = 0;
        // Calcule current order
        for (; i < index && iAdded < addedElements.size() && iDb < super.size(); i++) {
            final T dbElement = getMostRecentVersion(iDb);
            final T addedElement = addedElements.get(iAdded);
            if (getPageOrderedProvider().compare(dbElement, addedElement) < 0) {
                iDb++;
            } else {
                iAdded++;
            }
        }

        // If index has been reached and db and addCache still has elements
        if (i == index && iAdded < addedElements.size() && iDb < super.size()) {
            final T dbElement = getMostRecentVersion(iDb);
            final T addedElement = addedElements.get(iAdded);
            if (getPageOrderedProvider().compare(dbElement, addedElement) < 0) {
                return dbElement;
            } else {
                return addedElement;
            }
        } else {
            if (i <= index && iDb < super.size()) {
                return super.get(iDb + index - i);
            } else {
                return addedElements.get(iAdded + index - i);
            }
        }
    }

    private T getMostRecentVersion(int dbIndex) {
        final T element = super.get(dbIndex);
        final int updatedIndex = updatedElements.indexOf(element);
        if (updatedIndex == -1) {
            return element;
        } else {
            return updatedElements.get(updatedIndex);
        }
    }
}
