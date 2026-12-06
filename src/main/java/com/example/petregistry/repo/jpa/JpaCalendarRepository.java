package com.example.petregistry.repo.jpa;

import com.example.petregistry.db.JpaManager;
import com.example.petregistry.model.TimeOff;
import com.example.petregistry.model.WorkBreak;
import com.example.petregistry.model.WorkHours;
import com.example.petregistry.repo.CalendarRepository;

import java.util.List;

public class JpaCalendarRepository implements CalendarRepository {

    @Override
    public List<WorkHours> workHours(int caretakerId) {
        return JpaManager.call(s -> s.createQuery(
                "from WorkHours w where w.caretaker.id = :c order by w.dayOfWeek, w.startTime", WorkHours.class)
                .setParameter("c", caretakerId).getResultList());
    }

    @Override
    public void replaceWorkHours(int caretakerId, List<WorkHours> items) {
        JpaManager.run(s -> {
            s.createMutationQuery("delete from WorkHours w where w.caretaker.id = :c").setParameter("c", caretakerId).executeUpdate();
            items.forEach(s::persist);
        });
    }

    @Override
    public List<WorkBreak> breaks(int caretakerId) {
        return JpaManager.call(s -> s.createQuery(
                "from WorkBreak b where b.caretaker.id = :c order by b.dayOfWeek, b.startTime", WorkBreak.class)
                .setParameter("c", caretakerId).getResultList());
    }

    @Override
    public void replaceBreaks(int caretakerId, List<WorkBreak> items) {
        JpaManager.run(s -> {
            s.createMutationQuery("delete from WorkBreak b where b.caretaker.id = :c").setParameter("c", caretakerId).executeUpdate();
            items.forEach(s::persist);
        });
    }

    @Override
    public List<TimeOff> timeOffOfCaretaker(int caretakerId) {
        return JpaManager.call(s -> s.createQuery("from TimeOff t where t.caretaker.id = :c order by t.from", TimeOff.class)
                .setParameter("c", caretakerId).getResultList());
    }

    @Override
    public List<TimeOff> timeOffOfCompany(int companyId) {
        return JpaManager.call(s -> s.createQuery("from TimeOff t where t.company.id = :c order by t.from", TimeOff.class)
                .setParameter("c", companyId).getResultList());
    }

    @Override
    public TimeOff saveTimeOff(TimeOff timeOff) {
        JpaManager.run(s -> {
            if (timeOff.isNew()) {
                s.persist(timeOff);
            } else {
                s.merge(timeOff);
            }
        });
        return timeOff;
    }

    @Override
    public void deleteTimeOff(int id) {
        JpaManager.run(s -> s.createMutationQuery("delete from TimeOff t where t.id = :id").setParameter("id", id).executeUpdate());
    }
}
