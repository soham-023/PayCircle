package com.paycircle.service;

import com.paycircle.dto.UpiPaymentDetailsResponse;
import com.paycircle.entity.PaymentRequest;
import com.paycircle.entity.User;
import com.paycircle.enums.RequestStatus;
import com.paycircle.exception.BadRequestException;
import com.paycircle.exception.ResourceNotFoundException;
import com.paycircle.exception.UnauthorizedException;
import com.paycircle.repository.PaymentRequestRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PaymentRequestServiceTest {

    @Mock
    private PaymentRequestRepository paymentRequestRepository;

    @Mock
    private UserService userService;

    @InjectMocks
    private PaymentRequestService paymentRequestService;

    static User user(long id, String name, String upiId) {
        User u = new User();
        u.setId(id);
        u.setName(name);
        u.setUpiId(upiId);
        return u;
    }

    private final User sender = user(1L, "Asha", "asha@okaxis");
    private final User recipient = user(2L, "Ravi", null);

    private void signedInAs(User u) {
        when(userService.getCurrentAuthenticatedUser()).thenReturn(u);
    }

    private void storedRequest() {
        PaymentRequest r = PaymentRequest.builder()
                .id(9L).sender(sender).recipient(recipient)
                .amount(new BigDecimal("250.00")).status(RequestStatus.PENDING).build();
        when(paymentRequestRepository.findById(9L)).thenReturn(Optional.of(r));
    }

    @Test
    @DisplayName("recipient gets UPI details that pay the sender")
    void recipientSeesDetails() {
        signedInAs(recipient);
        storedRequest();

        UpiPaymentDetailsResponse details = paymentRequestService.getUpiPaymentDetails(9L);

        assertEquals("asha@okaxis", details.getPayeeUpiId());
        assertEquals(0, new BigDecimal("250.00").compareTo(details.getAmount()));
    }

    @Test
    @DisplayName("sender can also open the details of their own request")
    void senderSeesDetails() {
        signedInAs(sender);
        storedRequest();

        assertNotNull(paymentRequestService.getUpiPaymentDetails(9L).getUpiUri());
    }

    @Test
    @DisplayName("a third user cannot read the payee's UPI details")
    void outsiderIsRefused() {
        signedInAs(user(3L, "Meera", null));
        storedRequest();

        assertThrows(UnauthorizedException.class, () -> paymentRequestService.getUpiPaymentDetails(9L));
    }

    @Test
    @DisplayName("payee without a UPI ID gets a clear 400")
    void payeeWithoutUpi() {
        sender.setUpiId(" ");
        signedInAs(recipient);
        storedRequest();

        BadRequestException ex = assertThrows(BadRequestException.class, () -> paymentRequestService.getUpiPaymentDetails(9L));
        assertTrue(ex.getMessage().contains("Asha"));
    }

    @Test
    @DisplayName("unknown request id is not found")
    void unknownRequest() {
        signedInAs(recipient);
        when(paymentRequestRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> paymentRequestService.getUpiPaymentDetails(404L));
    }
}
