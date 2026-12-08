package ma.urbaneye.identity.city;

import ma.urbaneye.identity.audit.AuditAction;
import ma.urbaneye.identity.audit.AuditService;
import ma.urbaneye.identity.audit.AuditTargetType;

import ma.urbaneye.identity.city.dto.CityResponse;
import ma.urbaneye.identity.city.dto.CreateCityRequest;
import ma.urbaneye.identity.city.dto.UpdateCityRequest;

import ma.urbaneye.identity.common.exception.BusinessRuleException;
import ma.urbaneye.identity.common.exception.ConflictException;
import ma.urbaneye.identity.common.exception.ResourceNotFoundException;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class CityService {

    private final CityRepository cityRepository;
    private final AuditService auditService;

    public CityService(
            CityRepository cityRepository,
            AuditService auditService) {

        this.cityRepository = cityRepository;
        this.auditService = auditService;
    }

    public City getById(Long id) {

        return cityRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "City not found"
                        )
                );
    }

    public City getByCode(String code) {

        return cityRepository.findByCode(
                        normalizeCode(code)
                )
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "City not found"
                        )
                );
    }

    public City getEnabledById(Long id) {

        City city = getById(id);

        if (!city.isEnabled()) {

            throw new BusinessRuleException(
                    "The selected city is disabled"
            );
        }

        return city;
    }

    public CityResponse findById(Long id) {

        return CityMapper.toResponse(
                getById(id)
        );
    }

    public CityResponse findByCode(String code) {

        return CityMapper.toResponse(
                getByCode(code)
        );
    }

    public Page<CityResponse> findAll(
            Pageable pageable) {

        return cityRepository.findAll(pageable)
                .map(CityMapper::toResponse);
    }

    public List<CityResponse> findAllEnabled() {

        return cityRepository
                .findAllByEnabledTrueOrderByNameAsc()
                .stream()
                .map(CityMapper::toResponse)
                .toList();
    }

    @Transactional
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public CityResponse create(
            CreateCityRequest request,
            Long actorId) {

        String code = normalizeCode(
                request.code()
        );

        if (cityRepository.existsByCode(code)) {

            throw new ConflictException(
                    "City code already exists"
            );
        }

        City city = new City(
                request.name().strip(),
                code,
                request.region().strip()
        );

        city = cityRepository.saveAndFlush(city);

        auditService.log(
                actorId,
                AuditAction.CITY_CREATED,
                AuditTargetType.CITY,
                city.getId(),
                "City created: " + city.getCode()
        );

        return CityMapper.toResponse(city);
    }

    @Transactional
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public CityResponse update(
            Long id,
            UpdateCityRequest request,
            Long actorId) {

        City city = getById(id);

        city.updateDetails(
                request.name().strip(),
                request.region().strip()
        );

        cityRepository.flush();

        auditService.log(
                actorId,
                AuditAction.CITY_UPDATED,
                AuditTargetType.CITY,
                city.getId(),
                "City details updated"
        );

        return CityMapper.toResponse(city);
    }

    @Transactional
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public CityResponse enable(
            Long id,
            Long actorId) {

        City city = getById(id);

        if (city.isEnabled()) {
            return CityMapper.toResponse(city);
        }

        city.enable();

        cityRepository.flush();

        auditService.log(
                actorId,
                AuditAction.CITY_ENABLED,
                AuditTargetType.CITY,
                city.getId(),
                "City enabled"
        );

        return CityMapper.toResponse(city);
    }

    @Transactional
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public CityResponse disable(
            Long id,
            Long actorId) {

        City city = getById(id);

        if (!city.isEnabled()) {
            return CityMapper.toResponse(city);
        }

        city.disable();

        cityRepository.flush();

        auditService.log(
                actorId,
                AuditAction.CITY_DISABLED,
                AuditTargetType.CITY,
                city.getId(),
                "City disabled"
        );

        return CityMapper.toResponse(city);
    }

    private String normalizeCode(String code) {

        return code.strip()
                .toUpperCase(Locale.ROOT);
    }
}