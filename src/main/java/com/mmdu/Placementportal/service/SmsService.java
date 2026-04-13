package com.mmdu.Placementportal.service;

import com.twilio.Twilio;
import com.twilio.rest.api.v2010.account.Message;
import com.twilio.type.PhoneNumber;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class SmsService {

    @Value("${twilio.account-sid}")
    private String accountSid;

    @Value("${twilio.auth-token}")
    private String authToken;

    @Value("${twilio.phone-number}")
    private String fromNumber;

    @PostConstruct
    public void init() {
        Twilio.init(accountSid, authToken);
    }

    public void sendSms(String toPhone, String message) {
        try {
            // Phone number must be in +91XXXXXXXXXX format
            String formatted = toPhone.startsWith("+")
                    ? toPhone : "+91" + toPhone;

            Message.creator(
                    new PhoneNumber(formatted),
                    new PhoneNumber(fromNumber),
                    message
            ).create();

            log.info("SMS sent to {}", formatted);
        } catch (Exception e) {
            // SMS fail hone pe app crash nahi hogi
            log.error("SMS failed for {}: {}", toPhone, e.getMessage());
        }
    }
}