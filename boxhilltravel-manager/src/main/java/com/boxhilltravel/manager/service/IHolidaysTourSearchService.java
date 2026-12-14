package com.boxhilltravel.manager.service;

/**
 * H5 tour search read model service.
 */
public interface IHolidaysTourSearchService {

    /**
     * Rebuild one tour search row.
     *
     * @param tourId tour id
     */
    void rebuildTourSearch(Long tourId);

    /**
     * Delete one tour search row.
     *
     * @param tourId tour id
     */
    void deleteTourSearch(Long tourId);

    /**
     * Rebuild the search row of every tour that is not deleted, and remove rows of deleted tours.
     * One-off job after destination names change (search text is a snapshot made when a tour is saved).
     *
     * @return number of tours rebuilt
     */
    int rebuildAllTourSearch();

}
