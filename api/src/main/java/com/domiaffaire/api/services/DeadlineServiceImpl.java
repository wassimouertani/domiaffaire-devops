package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.DeadlineCountDTO;
import com.domiaffaire.api.dto.DeadlineDTO;
import com.domiaffaire.api.dto.DeadlineFilterRequest;
import com.domiaffaire.api.dto.FileDTO;
import com.domiaffaire.api.entities.Deadline;
import com.domiaffaire.api.entities.DomiciliationRequest;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.PaymentMode;
import com.domiaffaire.api.exceptions.UserNotFoundException;
import com.domiaffaire.api.mappers.Mapper;
import com.domiaffaire.api.repositories.DeadlineRepository;
import com.domiaffaire.api.repositories.DomiciliationRequestRepository;
import com.domiaffaire.api.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DeadlineServiceImpl implements DeadlineService{
    private final DeadlineRepository deadlineRepository;
    private final UserRepository userRepository;
    private final DomiciliationRequestRepository domiciliationRequestRepository;
    private final Mapper mapper;



    @Override
    @Scheduled(fixedRate = 1000)
    public void checkDeadlines() {
        List<DomiciliationRequest> requests = domiciliationRequestRepository.findAllByDeadlineNotNull();
        LocalDateTime now = LocalDateTime.now();

        for (DomiciliationRequest request : requests) {
            if (request.getDeadline() != null && !request.isEmailSent()) {
                LocalDateTime limitedDate = request.getDeadline().getLimitedDate();
                rappelSiEcheanceProche(request, limitedDate, now);
                traiterEcheanceDepassee(request, limitedDate, now);
            }
        }
    }

    // Moins de 5 jours avant la date limite (ou après) : rappel. emailSent vaut true le temps de
    // l'enregistrement puis revient à false en mémoire, comme en v0.
    private void rappelSiEcheanceProche(DomiciliationRequest request, LocalDateTime limitedDate, LocalDateTime now) {
        if (!now.isAfter(limitedDate.minusDays(5))) {
            return;
        }
        log.info("Reminder: Payment Due Your payment is due in 5 days.");
        request.setEmailSent(true);
        domiciliationRequestRepository.save(request);
        request.setEmailSent(false);
    }

    // Date limite dépassée : période impayée comptée et échéance repoussée d'une période.
    // emailSent vaut déjà false ici (rappel ci-dessus) : les bascules true/false de v0 sans effet sont retirées.
    private void traiterEcheanceDepassee(DomiciliationRequest request, LocalDateTime limitedDate, LocalDateTime now) {
        if (!now.isAfter(limitedDate)) {
            return;
        }
        log.info("Alert: Payment Overdue Your payment is overdue.");
        Deadline deadline = request.getDeadline();
        repousserEcheance(deadline, request.getPaymentMode());
        deadline.setCounterOfNotPaidPeriods(deadline.getCounterOfNotPaidPeriods() + 1);
        deadlineRepository.save(deadline);
        domiciliationRequestRepository.save(request);
    }

    // 3, 6 ou 12 mois selon le mode de paiement ; sans mode, les dates ne bougent pas (comme en v0).
    private static void repousserEcheance(Deadline deadline, PaymentMode mode) {
        if (mode == null) {
            return;
        }
        long mois = switch (mode) {
            case QUARTER -> 3;
            case SEMESTER -> 6;
            case ANNUALLY -> 12;
        };
        deadline.setDateBeginig(deadline.getDateBeginig().plusMonths(mois));
        deadline.setLimitedDate(deadline.getLimitedDate().plusMonths(mois));
    }

    @Override
    public List<DeadlineDTO> getDeadlinesBetweenTwoDates(DeadlineFilterRequest request) {
        List<Deadline> deadlines = deadlineRepository.findAllByLimitedDateBetween(request.getDate1(),request.getDate2());
        List<DeadlineDTO> deadlineDTOS = new ArrayList<>();
        for(Deadline deadline:deadlines){
            User client = domiciliationRequestRepository.findByDeadline(deadline).getClient();
            DeadlineDTO deadlineDTO= mapper.fromDeadlineToDeadlineDTO(deadline);
            deadlineDTO.setClient(client);
            deadlineDTOS.add(deadlineDTO);
        }
        return deadlineDTOS;
    }

    @Override
    public List<DeadlineDTO> getDeadlinesBetweenTwoDatesFixed() {
        List<Deadline> deadlines = deadlineRepository.findAllByLimitedDateBetween(LocalDateTime.now(),LocalDateTime.now().plusDays(14));
        List<DeadlineDTO> deadlineDTOS = new ArrayList<>();
        for(Deadline deadline:deadlines){
            User client = domiciliationRequestRepository.findByDeadline(deadline).getClient();
            DeadlineDTO deadlineDTO= mapper.fromDeadlineToDeadlineDTO(deadline);
            deadlineDTO.setClient(client);
            deadlineDTOS.add(deadlineDTO);
        }
        return deadlineDTOS;
    }

    @Override
    public List<DeadlineDTO> getDeadlinesOfClientAuthenticated() throws UserNotFoundException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        User authenticatedUser = userRepository.findFirstByEmail(authentication.getName()).orElse(null);
        if (authenticatedUser == null) {
            throw new UserNotFoundException("Authenticated user not found.");
        }
        List<Deadline> deadlines = new ArrayList<>();
        List<DomiciliationRequest> domiciliationRequests = domiciliationRequestRepository.findAllByClient(authenticatedUser);
        for(DomiciliationRequest elmt:domiciliationRequests){
            if(elmt.getDeadline()!=null){
                deadlines.add(elmt.getDeadline());
            }
        }
        List<DeadlineDTO> deadlineDTOS = deadlines.stream()
                .map(deadline->mapper.fromDeadlineToDeadlineDTO(deadline))
                .collect(Collectors.toList());
        return deadlineDTOS;
    }

    @Override
    public List<DeadlineDTO> getDeadlinesOfClientById(String id) throws UserNotFoundException {
        Optional<User> client = userRepository.findById(id);
        if(client.isPresent()){
            List<Deadline> deadlines = new ArrayList<>();
            List<DomiciliationRequest> domiciliationRequests = domiciliationRequestRepository.findAllByClient(client.get());
            for(DomiciliationRequest elmt:domiciliationRequests){
                if(elmt.getDeadline()!=null){
                    deadlines.add(elmt.getDeadline());
                }
            }
            List<DeadlineDTO> deadlineDTOS = deadlines.stream()
                    .map(deadline->mapper.fromDeadlineToDeadlineDTO(deadline))
                    .collect(Collectors.toList());
            return deadlineDTOS;
        }else{
            throw new UserNotFoundException("User not found");
        }
    }

    @Override
    public List<DeadlineCountDTO> getDeadlineDistribution() {
        List<Deadline> deadlines = deadlineRepository.findAll();
        Map<String, Long> distribution = deadlines.stream()
                .collect(Collectors.groupingBy(this::getDelayRange, Collectors.counting()));

        return distribution.entrySet().stream()
                .map(entry -> new DeadlineCountDTO(entry.getKey(), entry.getValue().intValue()))
                .collect(Collectors.toList());
    }

    @Override
    public String getDelayRange(Deadline deadline) {
        long daysBetween = ChronoUnit.DAYS.between(LocalDateTime.now(), deadline.getLimitedDate());
        if (daysBetween <= 7) {
            return "7 jours";
        } else if (daysBetween <= 15) {
            return "15 jours";
        } else if (daysBetween <= 30) {
            return "30 jours";
        } else {
            return ">30 jours";
        }
    }
}
