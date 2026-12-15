package com.gestion.inventory.useCase.User;

import java.util.Locale;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gestion.inventory.domain.Profile;
import com.gestion.inventory.domain.Rol;
import com.gestion.inventory.domain.User;
import com.gestion.inventory.domain.dtorecust.UserRequest;
import com.gestion.inventory.exception.ValidacionException;
import com.gestion.inventory.repository.ProfileRepository;
import com.gestion.inventory.repository.RolRepository;
import com.gestion.inventory.repository.UserRepository;
import com.gestion.inventory.sevice.IUserService;

@Service
public class UpdateUser {

    @Autowired IUserService userService;
    @Autowired UserRepository userRepository;
    @Autowired ProfileRepository profileRepository;
    @Autowired RolRepository rolRepository;
    @Autowired PasswordEncoder passwordEncoder;

    @Transactional
    public User execute(Long id, UserRequest request) {
        User user = userService.getById(id);
        if (user == null) throw new ValidacionException("Usuario no encontrado con ID: " + id);

        if (request.getEmail() != null) {
            String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
            if (email.isBlank()) throw new ValidacionException("El correo electrónico es obligatorio");
            if (!email.equalsIgnoreCase(user.getEmail())
                    && userRepository.existsByEmailIgnoreCaseAndIdUserNot(email, id)) {
                throw new ValidacionException("Ya existe otro usuario registrado con ese correo electrónico.");
            }
            user.setEmail(email);
        }

        if (request.getPassword() != null && !request.getPassword().isBlank()) {
            user.setPassword(passwordEncoder.encode(request.getPassword()));
        }

        Rol rol = user.getRol();
        if (request.getRolId() != null) {
            rol = rolRepository.findById(request.getRolId()).orElse(rol);
            user.setRol(rol);
        }

        Profile profile = user.getProfile();
        if (profile == null) profile = new Profile();

        if (request.getCi() != null && request.getCi() > 0) {
            Long profileId = profile.getIdProfile();
            boolean ciDuplicado = profileId == null
                    ? profileRepository.existsByCi(request.getCi())
                    : profileRepository.existsByCiAndIdProfileNot(request.getCi(), profileId);
            if (ciDuplicado) {
                throw new ValidacionException("Ya existe otro usuario registrado con ese CI.");
            }
            profile.setCi(request.getCi());
        } else if (request.getCi() != null) {
            profile.setCi(request.getCi());
        }

        if (request.getName() != null) profile.setName(request.getName());
        if (request.getLastName() != null) profile.setLastName(request.getLastName());
        if (request.getTelefono() != null) profile.setTelefono(request.getTelefono());
        if (rol != null) profile.setCargo(rol.getCargo());

        profileRepository.save(profile);
        user.setProfile(profile);
        return userService.save(user);
    }
}
