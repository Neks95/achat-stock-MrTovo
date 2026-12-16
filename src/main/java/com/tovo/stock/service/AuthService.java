package com.tovo.stock.service;

import com.tovo.stock.entity.Utilisateur;
import com.tovo.stock.repository.UtilisateurRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class AuthService {

    private final UtilisateurRepository utilisateurRepo;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UtilisateurRepository utilisateurRepo, PasswordEncoder passwordEncoder) {
        this.utilisateurRepo = utilisateurRepo;
        this.passwordEncoder = passwordEncoder;
    }

    public Optional<Utilisateur> login(String email, String motDePasse) {
        if (email == null || motDePasse == null) return Optional.empty();
        Optional<Utilisateur> opt = utilisateurRepo.findByEmailIgnoreCase(email.trim());
        if (opt.isEmpty()) return Optional.empty();
        Utilisateur u = opt.get();
        if (u.getMdp() == null || !passwordEncoder.matches(motDePasse, u.getMdp())) return Optional.empty();
        return opt;
    }
}
