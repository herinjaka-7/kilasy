package hei.school;

import org.springframework.stereotype.Component;

/**
 * Simulated SMS provider: the message is written to the log instead of being sent.
 */
@Component
public class LogSmsSender implements SmsSender {

    @Override
    public void send(String phone, String message) {
        System.out.println("[SMS] " + phone + " : " + message);
    }
}
