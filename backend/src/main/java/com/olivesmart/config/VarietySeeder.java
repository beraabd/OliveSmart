package com.olivesmart.config;

import com.olivesmart.entity.Variety;
import com.olivesmart.repository.VarietyRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Initialise le référentiel des variétés marocaines mentionnées dans le sujet OLV-7
 * uniquement si la table est vide.
 */
@Component
public class VarietySeeder implements CommandLineRunner {

    private final VarietyRepository varietyRepository;

    public VarietySeeder(VarietyRepository varietyRepository) {
        this.varietyRepository = varietyRepository;
    }

    @Override
    public void run(String... args) {
        if (varietyRepository.count() == 0) {
            varietyRepository.saveAll(List.of(
                    new Variety("Picholine marocaine", "Variété principale au Maroc (huile et table)", "DUAL"),
                    new Variety("Haouzia", "Sélection clonale marocaine vigoureuse", "DUAL"),
                    new Variety("Menara", "Sélection clonale marocaine adaptée aux zones irriguées", "DUAL")
            ));
        }
    }
}
