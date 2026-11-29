package hei.school;

/**
 * Delivers a notification to a student by SMS.
 * The implementation is the provider; the grading code only knows this contract,
 * so switching to a real provider does not require changing the notation code.
 */
public interface SmsSender {

    void send(String phone, String message);
}
