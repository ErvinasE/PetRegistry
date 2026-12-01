package com.example.petregistryapi.service;

import com.example.petregistryapi.dto.CaretakerRequest;
import com.example.petregistryapi.dto.CaretakerResponse;
import com.example.petregistryapi.entity.Caretaker;
import com.example.petregistryapi.entity.Company;
import com.example.petregistryapi.exception.BusinessRuleException;
import com.example.petregistryapi.exception.InvalidInputException;
import com.example.petregistryapi.exception.NotFoundException;
import com.example.petregistryapi.repository.CaretakerRepository;
import com.example.petregistryapi.repository.CompanyRepository;
import com.example.petregistryapi.repository.ReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class CaretakerService {

    private final CaretakerRepository caretakerRepository;
    private final CompanyRepository companyRepository;
    private final ReservationRepository reservationRepository;
    private final UserRules userRules;

    public CaretakerService(CaretakerRepository caretakerRepository, CompanyRepository companyRepository,
                            ReservationRepository reservationRepository, UserRules userRules) {
        this.caretakerRepository = caretakerRepository;
        this.companyRepository = companyRepository;
        this.reservationRepository = reservationRepository;
        this.userRules = userRules;
    }

    public List<CaretakerResponse> search(String text, Integer companyId) {
        return caretakerRepository.search(UserRules.blankToNull(text), companyId).stream()
                .map(CaretakerResponse::from)
                .toList();
    }

    public CaretakerResponse get(int id) {
        return CaretakerResponse.from(find(id));
    }

    @Transactional
    public CaretakerResponse create(CaretakerRequest request) {
        Caretaker caretaker = new Caretaker();
        checkAndApply(null, caretaker, request);
        return CaretakerResponse.from(caretakerRepository.save(caretaker));
    }

    @Transactional
    public CaretakerResponse update(int id, CaretakerRequest request) {
        Caretaker caretaker = find(id);
        checkAndApply(id, caretaker, request);
        return CaretakerResponse.from(caretaker);
    }

    @Transactional
    public void delete(int id) {
        Caretaker caretaker = find(id);
        long count = reservationRepository.countByCaretakerId(id);
        if (count > 0) {
            throw new BusinessRuleException("Prižiūrėtojo „" + caretaker.getFullName()
                    + "“ pašalinti negalima: jam priskirta rezervacijų (" + count + ")");
        }
        caretakerRepository.delete(caretaker);   // company_id is on this row, so the link goes too
    }

    private Caretaker find(int id) {
        return caretakerRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Prižiūrėtojas nerastas: " + id));
    }

    // All checks first, and the entity is changed only when every check passed.
    private void checkAndApply(Integer id, Caretaker caretaker, CaretakerRequest request) {
        Map<String, String> errors = userRules.check(id, request.username(), request.email(), request.password());

        Company company = null;
        if (request.companyId() != null) {
            company = companyRepository.findById(request.companyId()).orElse(null);
            if (company == null) {
                errors.put("companyId", "Tokios įmonės nėra");
            }
        }
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }

        userRules.apply(caretaker, request.username(), request.password(), request.email(),
                request.firstName(), request.lastName(), request.phone());
        caretaker.setBio(request.bio());
        caretaker.setExperienceYears(request.experienceYears() == null ? 0 : request.experienceYears());
        caretaker.setCompany(company);
    }
}
