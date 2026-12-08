package ma.urbaneye.identity.role;

import ma.urbaneye.identity.common.exception.ResourceNotFoundException;
import ma.urbaneye.identity.role.dto.RoleResponse;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class RoleService {

    private final RoleRepository roleRepository;

    public RoleService(RoleRepository roleRepository) {
        this.roleRepository = roleRepository;
    }

    public Role getById(Long id) {

        return roleRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Role not found"
                        )
                );
    }

    public Role getByName(RoleName name) {

        return roleRepository.findByName(name)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Role not found: " + name
                        )
                );
    }

    public RoleResponse findById(Long id) {

        return RoleMapper.toResponse(
                getById(id)
        );
    }

    public List<RoleResponse> findAll() {

        return roleRepository.findAll()
                .stream()
                .map(RoleMapper::toResponse)
                .toList();
    }
}