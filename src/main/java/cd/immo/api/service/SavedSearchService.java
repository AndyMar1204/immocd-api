package cd.immo.api.service;

import cd.immo.api.dto.*;
import cd.immo.api.entity.Property;
import cd.immo.api.entity.SavedSearch;
import cd.immo.api.event.PropertyPublishedEvent;
import cd.immo.api.entity.User;
import cd.immo.api.exception.BadRequestException;
import cd.immo.api.exception.ResourceNotFoundException;
import cd.immo.api.repository.PropertyRepository;
import cd.immo.api.repository.SavedSearchRepository;
import cd.immo.api.repository.UserRepository;
import cd.immo.api.specification.PropertySpecifications;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static cd.immo.api.enums.PropertyStatus.PUBLISHED;

/** Recherches enregistrées (alertes) des locataires et acheteurs. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class SavedSearchService {

    static final int MAX_PER_USER = 10;

    private final SavedSearchRepository savedSearchRepository;
    private final PropertyRepository propertyRepository;
    private final UserRepository userRepository;
    private final PropertyService propertyService;
    private final ObjectMapper objectMapper;
    private final NotificationService notificationService;

    /** Mes recherches, avec le nombre d'annonces mises en ligne depuis ma dernière consultation. */
    public List<SavedSearchResponse> list(User user) {
        return savedSearchRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public SavedSearchResponse create(User user, SavedSearchRequest req) {
        if (savedSearchRepository.countByUserId(user.getId()) >= MAX_PER_USER) {
            throw new BadRequestException("SAVED_SEARCH_LIMIT",
                    "Vous avez atteint la limite de " + MAX_PER_USER + " recherches enregistrées.");
        }
        SavedSearch search = savedSearchRepository.save(SavedSearch.builder()
                .user(userRepository.getReferenceById(user.getId()))
                .name(req.name().trim())
                .criteriaJson(write(req.criteria()))
                .lastCheckedAt(LocalDateTime.now())
                .build());
        return toResponse(search);
    }

    @Transactional
    public void delete(User user, Long id) {
        savedSearchRepository.delete(findOwned(user, id));
    }

    /** Exécute la recherche (annonces publiées uniquement) et remet le compteur de nouveautés à zéro. */
    @Transactional
    public PageResponse<PropertyResponse> results(User user, Long id, Pageable pageable) {
        SavedSearch search = findOwned(user, id);
        search.setLastCheckedAt(LocalDateTime.now());
        return propertyService.search(read(search.getCriteriaJson()), pageable);
    }

    /**
     * Annonce mise en ligne : prévient (une seule fois par personne) les locataires / acheteurs dont une
     * recherche enregistrée correspond. Exécuté dans la transaction de la publication.
     */
    @EventListener
    @Transactional
    public void onPropertyPublished(PropertyPublishedEvent event) {
        Property property = propertyRepository.findWithOwnerById(event.propertyId()).orElse(null);
        if (property == null) {
            return;
        }
        Set<Long> notified = new HashSet<>();
        for (SavedSearch search : savedSearchRepository.findAllActiveWithUser()) {
            Long userId = search.getUser().getId();
            if (notified.contains(userId) || userId.equals(property.getOwner().getId())
                    || !search.getUser().getRole().isSeeker()) {
                continue;
            }
            try {
                boolean matches = propertyRepository.exists(PropertySpecifications.hasId(property.getId())
                        .and(PropertySpecifications.hasStatus(PUBLISHED))
                        .and(PropertySpecifications.withCriteria(read(search.getCriteriaJson()))));
                if (matches) {
                    notificationService.savedSearchMatch(search.getUser(), search.getName(), property);
                    notified.add(userId);
                }
            } catch (IllegalStateException e) {
                log.warn("Recherche enregistrée {} ignorée : {}", search.getId(), e.getMessage());
            }
        }
    }

    private SavedSearchResponse toResponse(SavedSearch s) {
        PropertySearchCriteria criteria = read(s.getCriteriaJson());
        long newCount = propertyRepository.count(PropertySpecifications.hasStatus(PUBLISHED)
                .and(PropertySpecifications.withCriteria(criteria))
                .and(PropertySpecifications.publishedAfter(s.getLastCheckedAt())));
        return new SavedSearchResponse(s.getId(), s.getName(), criteria, newCount, s.getLastCheckedAt(), s.getCreatedAt());
    }

    private SavedSearch findOwned(User user, Long id) {
        return savedSearchRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Recherche enregistrée", id));
    }

    private String write(PropertySearchCriteria criteria) {
        try {
            return objectMapper.writeValueAsString(criteria);
        } catch (JsonProcessingException e) {
            throw new BadRequestException("INVALID_CRITERIA", "Critères de recherche invalides.");
        }
    }

    private PropertySearchCriteria read(String json) {
        try {
            return objectMapper.readValue(json, PropertySearchCriteria.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Critères enregistrés illisibles : " + json, e);
        }
    }
}
