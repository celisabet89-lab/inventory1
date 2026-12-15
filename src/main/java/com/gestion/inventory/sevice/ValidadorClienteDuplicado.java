package com.gestion.inventory.sevice;

import java.text.Normalizer;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.gestion.inventory.domain.Cliente;
import com.gestion.inventory.exception.ValidacionException;
import com.gestion.inventory.repository.ClienteRepository;

@Component
public class ValidadorClienteDuplicado {

    private final ClienteRepository clienteRepository;

    public ValidadorClienteDuplicado(ClienteRepository clienteRepository) {
        this.clienteRepository = clienteRepository;
    }

    public void validar(Cliente candidato, Long idExcluir) {
        List<Cliente> existentes = clienteRepository.findAll();
        String ciCandidato = normalizarCi(candidato.getCi());

        boolean duplicado = existentes.stream().anyMatch(actual -> {
            if (idExcluir != null && Objects.equals(actual.getIdCliente(), idExcluir)) return false;

            String ciActual = normalizarCi(actual.getCi());
            if (!ciCandidato.isEmpty() && !ciActual.isEmpty()) {
                return ciCandidato.equals(ciActual);
            }

            return mismaFicha(candidato, actual);
        });

        if (duplicado) {
            throw new ValidacionException(
                    "Ya existe un cliente con ese CI/NIT o con los mismos datos de identidad y contacto.");
        }
    }

    private boolean mismaFicha(Cliente a, Cliente b) {
        String nombreA = normalizarTexto(a.getNombre());
        String apellidoA = normalizarTexto(a.getApellido());
        String nombreB = normalizarTexto(b.getNombre());
        String apellidoB = normalizarTexto(b.getApellido());

        if (nombreA.isEmpty() || apellidoA.isEmpty()) return false;
        if (!nombreA.equals(nombreB) || !apellidoA.equals(apellidoB)) return false;
        if (!Objects.equals(a.getTelefono(), b.getTelefono())) return false;

        return normalizarCorreo(a.getGmail()).equals(normalizarCorreo(b.getGmail()));
    }

    private String normalizarCi(String valor) {
        return valor == null ? "" : valor.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
    }

    private String normalizarCorreo(String valor) {
        return valor == null ? "" : valor.trim().toLowerCase();
    }

    private String normalizarTexto(String valor) {
        if (valor == null) return "";
        return Normalizer.normalize(valor.trim().toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("\\s+", " ");
    }
}
