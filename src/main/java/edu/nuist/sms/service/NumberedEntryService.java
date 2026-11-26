package edu.nuist.sms.service;

import edu.nuist.sms.entity.NumberedEntry;

import java.util.List;

public interface NumberedEntryService<T extends NumberedEntry> {
    List<T> search(String number, String name) throws ServiceException;

    void create(String number, String name) throws ServiceException;

    void update(long id, String number, String name) throws ServiceException;

    void delete(long id) throws ServiceException;
}
