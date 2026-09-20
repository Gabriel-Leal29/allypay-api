package br.com.allypay.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String remetente;

    public void enviarCodigoRecuperacao(String destinatario, String codigo, int validadeMinutos) {
        try {
            MimeMessage mensagem = mailSender.createMimeMessage();
            // multipart = true: envia texto puro + HTML (alternative). Cliente sem HTML lê o texto.
            MimeMessageHelper helper = new MimeMessageHelper(mensagem, true, "UTF-8");

            if (remetente != null && !remetente.isBlank()) {
                helper.setFrom(remetente);
            }
            helper.setTo(destinatario);
            helper.setSubject("AllyPay - Recuperação de senha");
            helper.setText(
                    textoPuro(codigo, validadeMinutos),
                    html(codigo, validadeMinutos));

            mailSender.send(mensagem);
            log.info("E-mail de recuperação de senha enviado para {}", destinatario);
        } catch (MessagingException e) {
            // Falha ao montar a mensagem: trata como erro de infraestrutura (não expõe detalhe ao usuário).
            throw new IllegalStateException("Não foi possível enviar o e-mail de recuperação.", e);
        }
    }

    private String textoPuro(String codigo, int validadeMinutos) {
        return "Seu código de recuperação de senha é: " + codigo + "\n\n"
                + "Ele expira em " + validadeMinutos + " minutos. "
                + "Se você não solicitou esta recuperação, ignore este e-mail.";
    }

    private String html(String codigo, int validadeMinutos) {
        String template = """
                <!DOCTYPE html>
                <html lang="pt-BR">
                <body style="margin:0;padding:0;background-color:#efede6;font-family:Arial,Helvetica,sans-serif;">
                  <table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="background-color:#efede6;padding:24px 0;">
                    <tr>
                      <td align="center">
                        <table role="presentation" width="480" cellpadding="0" cellspacing="0" style="max-width:480px;width:100%;background-color:#ffffff;border-radius:12px;overflow:hidden;border:1px solid #e7e2d6;">
                          <tr>
                            <td style="background-color:#e0a11c;padding:20px 32px;">
                              <span style="color:#3a2d00;font-size:22px;font-weight:bold;letter-spacing:0.5px;">AllyPay</span>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:32px;color:#2b2a25;">
                              <h1 style="margin:0 0 12px;font-size:20px;color:#26231c;">Recuperação de senha</h1>
                              <p style="margin:0 0 20px;font-size:15px;line-height:1.5;color:#5c574c;">
                                Use o código abaixo para redefinir a sua senha no AllyPay:
                              </p>
                              <div style="text-align:center;margin:0 0 20px;">
                                <span style="display:inline-block;background-color:#fbf2da;border:1px dashed #e0a11c;border-radius:10px;padding:16px 28px;font-size:32px;font-weight:bold;letter-spacing:8px;color:#7a5600;">__CODIGO__</span>
                              </div>
                              <p style="margin:0 0 8px;font-size:14px;line-height:1.5;color:#5c574c;">
                                O código expira em <strong>__VALIDADE__ minutos</strong>.
                              </p>
                              <p style="margin:0;font-size:13px;line-height:1.5;color:#9a9385;">
                                Se você não solicitou esta recuperação, ignore este e-mail — a sua senha continua a mesma.
                              </p>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:16px 32px;background-color:#f7f4ec;border-top:1px solid #e7e2d6;">
                              <span style="font-size:12px;color:#9a9385;">Mensagem automática do AllyPay. Não responda a este e-mail.</span>
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """;
        return template
                .replace("__CODIGO__", codigo)
                .replace("__VALIDADE__", String.valueOf(validadeMinutos));
    }
}
