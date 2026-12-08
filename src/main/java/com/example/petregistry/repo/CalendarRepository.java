package com.example.petregistry.repo;

import com.example.petregistry.model.TimeOff;
import com.example.petregistry.model.WorkBreak;
import com.example.petregistry.model.WorkHours;

import java.util.List;

/** Working hours, breaks and time off (requirement 8). Database only: memory mode has no calendar. */
public interface CalendarRepository {

    List<WorkHours> workHours(int caretakerId);

    /** Deletes the old rows of the caretaker and saves the new ones, in one go. */
    void replaceWorkHours(int caretakerId, List<WorkHours> items);

    List<WorkBreak> breaks(int caretakerId);

    void replaceBreaks(int caretakerId, List<WorkBreak> items);

    List<TimeOff> timeOffOfCaretaker(int caretakerId);

    List<TimeOff> timeOffOfCompany(int companyId);

    /** New (id 0) = insert, otherwise update. */
    TimeOff saveTimeOff(TimeOff timeOff);

    void deleteTimeOff(int id);
}
