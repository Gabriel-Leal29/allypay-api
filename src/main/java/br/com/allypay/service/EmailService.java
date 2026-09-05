package br.com.allypay.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String remetente;

    public void enviarCodigoRecuperacao(String destinatario, String codigo, int validadeMinutos) {
        SimpleMailMessage mensagem = new SimpleMailMessage();
        mensagem.setFrom(remetente);
        mensagem.setTo(destinatario);
        mensagem.setSubject("AllyPay - Recuperação de senha");
        mensagem.setText(
                "Seu código de recuperação de senha é: " + codigo + "\n\n"
                        + "Ele expira em " + validadeMinutos + " minutos. "
                        + "Se você não solicitou esta recuperação, ignore este e-mail.");

        mailSender.send(mensagem);
        log.info("E-mail de recuperação de senha enviado para {}", destinatario);
    }
}
