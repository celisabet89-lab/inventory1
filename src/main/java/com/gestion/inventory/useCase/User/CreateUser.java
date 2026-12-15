package com.gestion.inventory.useCase.User;

import java.util.Locale;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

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
public class CreateUser {

    @Autowired IUserService userService;
    @Autowired UserRepository userRepository;
    @Autowired ProfileRepository profileRepository;
    @Autowired RolRepository rolRepository;
    @Autowired PasswordEncoder passwordEncoder;

    public User execute(UserRequest request) {
        if (request.getTelefono() == null) {
            throw new ValidacionException("El teléfono o celular del usuario es obligatorio");
        }

        String email = request.getEmail() == null ? "" : request.getEmail().trim().toLowerCase(Locale.ROOT);
        if (email.isBlank()) {
            throw new ValidacionException("El correo electrónico es obligatorio");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ValidacionException("Ya existe un usuario registrado con ese correo electrónico.");
        }
        if (request.getCi() != null && request.getCi() > 0 && profileRepository.existsByCi(request.getCi())) {
            throw new ValidacionException("Ya existe un usuario registrado con ese CI.");
        }

        Rol rol = null;
        if (request.getRolId() != null) {
            rol = rolRepository.findById(request.getRolId()).orElse(null);
        }

        Profile profile = new Profile();
        profile.setName(request.getName());
        profile.setLastName(request.getLastName());
        profile.setTelefono(request.getTelefono());
        profile.setCi(request.getCi());
        profile.setCargo(rol != null ? rol.getCargo() : null);
        profileRepository.save(profile);

        User user = new User();
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setProfile(profile);
        user.setRol(rol);
        return userService.save(user);
    }
}
