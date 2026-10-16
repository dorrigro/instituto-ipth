package br.com.harmonia.web;

import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;

@Controller
public class ErroPublicoController implements ErrorController {

    @RequestMapping("/error")
    public String error(HttpServletRequest request, Model model) {
        Object status = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        int code = 500;
        if (status instanceof Integer n) {
            code = n;
        } else if (status != null) {
            try {
                code = Integer.parseInt(status.toString());
            } catch (NumberFormatException ignored) {
                code = 500;
            }
        }
        if (code == HttpStatus.NOT_FOUND.value() || code == HttpStatus.FORBIDDEN.value()
                || code == HttpStatus.TOO_MANY_REQUESTS.value() || code == HttpStatus.METHOD_NOT_ALLOWED.value()) {
            model.addAttribute("titulo", "Indisponível");
        } else {
            model.addAttribute("titulo", "Indisponível");
        }
        return "erro";
    }
}
