package br.com.harmonia.repo;

import br.com.harmonia.domain.ContaBancaria;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ContaBancariaRepository extends JpaRepository<ContaBancaria, Long> {

    List<ContaBancaria> findAllByOrderByNomeAsc();

    List<ContaBancaria> findByAtivoTrueOrderByNomeAsc();

    long countByAtivoTrue();
}
