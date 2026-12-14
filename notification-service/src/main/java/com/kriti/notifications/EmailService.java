package com.kriti.notifications;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/** Renders HTML templates (src/main/resources/templates/email) and sends them with a plain-text fallback. */
@Service
public class EmailService {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a").withZone(ZoneId.of("Asia/Kolkata"));

    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;
    private final String from;

    public EmailService(JavaMailSender mailSender,
                        TemplateEngine templateEngine,
                        @Value("${app.mail.from}") String from) {
        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
        this.from = from;
    }

    public void sendOrderReceived(String to, UUID orderId, BigDecimal amount, Instant createdAt) {
        Context ctx = baseContext(orderId, amount, createdAt);
        String text = "Your order " + orderId + " for " + money(amount) + " has been received.";
        send(to, "Order received - " + orderId, "email/order-received", ctx, text);
    }

    public void sendOrderConfirmed(String to, UUID orderId, BigDecimal amount, Instant confirmedAt) {
        Context ctx = baseContext(orderId, amount, confirmedAt);
        String text = "Payment received. Your order " + orderId + " for " + money(amount) + " is confirmed.";
        send(to, "Order confirmed - " + orderId, "email/order-confirmed", ctx, text);
    }

    public void sendOrderCancelled(String to, UUID orderId, BigDecimal amount, String reason, Instant cancelledAt) {
        Context ctx = baseContext(orderId, amount, cancelledAt);
        ctx.setVariable("reason", reason == null ? "Payment could not be completed" : reason);
        String text = "Your order " + orderId + " was cancelled. Reason: "
                + (reason == null ? "Payment could not be completed" : reason);
        send(to, "Order cancelled - " + orderId, "email/order-cancelled", ctx, text);
    }

    public void sendPaymentSuccessful(String to, UUID orderId, UUID paymentId, BigDecimal amount, Instant paidAt) {
        Context ctx = baseContext(orderId, amount, paidAt);
        ctx.setVariable("paymentId", paymentId.toString());
        String text = "Payment of " + money(amount) + " received for order " + orderId
                + ". Payment ID: " + paymentId;
        send(to, "Payment successful - " + orderId, "email/payment-successful", ctx, text);
    }

    private Context baseContext(UUID orderId, BigDecimal amount, Instant when) {
        Context ctx = new Context();
        ctx.setVariable("orderId", orderId.toString());
        ctx.setVariable("amount", money(amount));
        ctx.setVariable("orderDate", DATE_FORMAT.format(when));
        return ctx;
    }

    private String money(BigDecimal amount) {
        return "\u20B9" + amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    private void send(String to, String subject, String template, Context ctx, String plainText) {
        String html = templateEngine.process(template, ctx);
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            System.out.println("Mail From Address: [" + from + "]");

            if (from == null || from.isBlank()) {
                throw new IllegalStateException(
                        "Mail sender address is missing. Check MAIL_USERNAME."
                );
            }
            helper.setFrom(from);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(plainText, html); // plain text first, HTML second
            mailSender.send(message);
        } catch (MessagingException e) {
            throw new IllegalStateException("Could not build email", e);
        }
    }
}
