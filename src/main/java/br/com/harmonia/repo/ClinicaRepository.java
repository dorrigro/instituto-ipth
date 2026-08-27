package br.com.harmonia.repo;

import br.com.harmonia.domain.Clinica;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClinicaRepository extends JpaRepository<Clinica, Long> {
}
