package com.bavis.budgetapp.services;

import com.bavis.budgetapp.dao.AccountRepository;
import com.bavis.budgetapp.dto.response.AccountResponseDto;
import com.bavis.budgetapp.constants.AccountType;
import com.bavis.budgetapp.constants.ConnectionStatus;
import com.bavis.budgetapp.constants.TemporalConstants;
import com.bavis.budgetapp.exception.AccountConnectionException;
import com.bavis.budgetapp.exception.PlaidServiceException;
import com.bavis.budgetapp.mapper.AccountMapper;
import com.bavis.budgetapp.entity.Account;
import com.bavis.budgetapp.entity.AccountVt;
import com.bavis.budgetapp.entity.Connection;
import com.bavis.budgetapp.entity.User;
import com.bavis.budgetapp.dto.request.ConnectAccountRequestDto;
import com.bavis.budgetapp.dto.request.UpdateAccountDto;
import com.bavis.budgetapp.model.LinkToken;
import com.bavis.budgetapp.service.ConnectionService;
import com.bavis.budgetapp.service.EffectivityService;
import com.bavis.budgetapp.service.PlaidService;
import com.bavis.budgetapp.service.TransactionService;
import com.bavis.budgetapp.service.UserService;
import com.bavis.budgetapp.service.impl.AccountServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.Spy;
import org.mockito.junit.MockitoJUnitRunner;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@RunWith(MockitoJUnitRunner.class)
@ActiveProfiles(profiles = "test")
public class AccountServiceTests {

    @Mock
    AccountRepository accountRepository;

    @Mock
    PlaidService plaidService;

    @Mock
    UserService userService;

    @Mock
    AccountMapper accountMapper;

    @Mock
    ConnectionService connectionService;

    @Mock
    TransactionService transactionService;

    @Spy
    EffectivityService effectivityService = new EffectivityService();

    @InjectMocks
    AccountServiceImpl accountService;

    private ConnectAccountRequestDto connectAccountRequestDto;
    private String accountId;
    private String accessToken;
    private Account expectedAccount;
    private static final Long OWNER_USER_ID = 10L;

    @BeforeEach
    public void setup() {
        connectAccountRequestDto = ConnectAccountRequestDto.builder()
                .plaidAccountId("plaid-account-id")
                .accountName("account-name")
                .publicToken("public-token")
                .accountType(AccountType.CHECKING)
                .build();

        // Arrange
        accountId = "account-id";
        accessToken = "access-token";
        Connection expectedConnection = Connection.builder()
                .connectionId(10L)
                .accessToken(accessToken)
                .build();
        expectedAccount = Account.builder()
                .accountId(accountId)
                .user(User.builder().userId(OWNER_USER_ID).build())
                .connection(expectedConnection)
                .validTimes(new ArrayList<>())
                .build();

        // the currently authenticated user owns expectedAccount
        lenient().when(userService.isCurrentAuthUser(OWNER_USER_ID)).thenReturn(true);
    }

    @Test
    void testDelete_CallsPlaidService() {
        // Mock
        when(accountRepository.findByAccountIdAndAsOf(eq(accountId), any())).thenReturn(Optional.of(expectedAccount));
        doNothing().when(plaidService).removeAccount(accessToken);

        // Act
        accountService.delete(accountId);

        // Verify
        Mockito.verify(plaidService, times(1)).removeAccount(accessToken);
    }

    @Test
    void testDelete_softDeletesAccount() {
        ArgumentCaptor<Account> argumentCaptor = ArgumentCaptor.forClass(Account.class);

        // Mock
        when(accountRepository.findByAccountIdAndAsOf(eq(accountId), any())).thenReturn(Optional.of(expectedAccount));
        doNothing().when(plaidService).removeAccount(accessToken);

        // Act
        accountService.delete(accountId);

        // Verify
        Mockito.verify(accountRepository, times(1)).save(argumentCaptor.capture());

        Account savedAccount = argumentCaptor.getValue();
        assertEquals(LocalDate.now().minusDays(1), savedAccount.getEndDate());
    }

    @Test
    void testDelete_plaidServicException_throwsException_nonRetry() {
        doThrow(new PlaidServiceException("Random exception")).when(plaidService).removeAccount(any());
        when(accountRepository.findByAccountIdAndAsOf(eq(accountId), any())).thenReturn(Optional.of(expectedAccount));

        PlaidServiceException e = assertThrows(PlaidServiceException.class, () -> {
            accountService.delete(accountId);
        });
        assertNotNull(e);
    }

    @Test
    void testDelete_plaidServicException_skipsThrowingException_retry() {
        doThrow(new PlaidServiceException("The Item you requested cannot be found")).when(plaidService).removeAccount(any());
        when(accountRepository.findByAccountIdAndAsOf(eq(accountId), any())).thenReturn(Optional.of(expectedAccount));

        assertDoesNotThrow(() -> accountService.delete(accountId));
    }

    @Test
    void testDelete_OwnedAccount_NoUserFetch() {
        // Mock
        when(accountRepository.findByAccountIdAndAsOf(eq(accountId), any())).thenReturn(Optional.of(expectedAccount));
        doNothing().when(plaidService).removeAccount(accessToken);

        // Act
        accountService.delete(accountId);

        // Verify
        Mockito.verify(userService, times(0)).readById(any(Long.class));
    }

    /**
     * A user must not be able to delete (or disconnect from Plaid) an Account owned by someone else
     */
    @Test
    void testDelete_AccountOwnedByAnotherUser_ThrowsAndDoesNotTouchPlaid() {
        // Arrange
        expectedAccount.setUser(User.builder().userId(999L).build());
        when(accountRepository.findByAccountIdAndAsOf(eq(accountId), any())).thenReturn(Optional.of(expectedAccount));

        // Act & Verify
        RuntimeException e = assertThrows(RuntimeException.class, () -> accountService.delete(accountId));
        assertEquals("Unable to locate Account with ID " + accountId, e.getMessage());
        Mockito.verify(plaidService, never()).removeAccount(any());
        Mockito.verify(accountRepository, never()).save(any());
    }

    /**
     * An Account with no owner can never be accessed
     */
    @Test
    void testFindEntity_AccountWithoutOwner_Throws() {
        expectedAccount.setUser(null);
        when(accountRepository.findByAccountIdAndAsOf(eq(accountId), any())).thenReturn(Optional.of(expectedAccount));

        assertThrows(RuntimeException.class, () -> accountService.findEntity(accountId, null));
    }

    @Test
    void testFindEntity_AccountOwnedByAuthUser_ReturnsAccount() {
        when(accountRepository.findByAccountIdAndAsOf(eq(accountId), any())).thenReturn(Optional.of(expectedAccount));

        assertEquals(expectedAccount, accountService.findEntity(accountId, null));
    }

    /**
     * Validate that connect account works successfully
     */
    @Test
    public void testConnectAccount_Success() {
        // Arrange
        AccountResponseDto accountResponseDto = AccountResponseDto.builder()
                .accountName(connectAccountRequestDto.getAccountName())
                .balance(1000.0)
                .accountType(connectAccountRequestDto.getAccountType())
                .build();
        User user = User.builder()
                .userId(10L)
                .username("username")
                .password("password")
                .build();
        String accessToken = "access-token";
        Connection connection = Connection.builder()
                .connectionId(1L)
                .connectionStatus(ConnectionStatus.CONNECTED)
                .accessToken(accessToken)
                .lastSyncTime(LocalDateTime.now())
                .build();
        Account account = Account.builder()
                .accountId("account-id")
                .connection(connection)
                .validTimes(new ArrayList<>())
                .build();
        double balance = 1000.0;

        // Mock
        when(plaidService.exchangeToken(connectAccountRequestDto.getPublicToken())).thenReturn(accessToken);
        when(plaidService.retrieveBalance(connectAccountRequestDto.getPlaidAccountId(), accessToken)).thenReturn(balance);
        when(userService.getCurrentAuthUser()).thenReturn(user);
        when(connectionService.create(any(Connection.class))).thenReturn(connection);
        when(accountRepository.save(any(Account.class))).thenReturn(account);
        when(accountMapper.toResponseDto(any(Account.class), any())).thenReturn(accountResponseDto);

        // Act
        AccountResponseDto createdAccountDto = accountService.connectAccount(connectAccountRequestDto);

        // Assert
        assertNotNull(createdAccountDto);
        assertEquals(AccountType.CHECKING, createdAccountDto.getAccountType());
        assertEquals(balance, createdAccountDto.getBalance());
        assertEquals("account-name", createdAccountDto.getAccountName());

        // Verify
        verify(plaidService, times(1)).exchangeToken(connectAccountRequestDto.getPublicToken());
        verify(plaidService, times(1)).retrieveBalance(connectAccountRequestDto.getPlaidAccountId(), accessToken);
        verify(userService, times(1)).getCurrentAuthUser();
        verify(connectionService, times(1)).create(any(Connection.class));
        verify(accountRepository, times(1)).save(any(Account.class));
        verify(accountMapper, times(1)).toResponseDto(any(Account.class), any());
    }

    /**
     * Validates our connect account method correctly handles invalid exchange of token
     */
    @Test
    public void testConnectAccount_PlaidServiceException_ExchangeToken_Failure() {
        // Arrange
        String plaidServiceExceptionMsg = "PlaidServiceException: [Invalid Response Code When Exchanging Public Token Via Plaid Client: [404]]";
        String connectAccountExceptionMsg = "An error occurred when creating an account: [" + plaidServiceExceptionMsg + "]";
        // Mock
        when(plaidService.exchangeToken(connectAccountRequestDto.getPublicToken())).thenThrow(new PlaidServiceException("Invalid Response Code When Exchanging Public Token Via Plaid Client: [404]"));

        // Act & Assert
        AccountConnectionException runtimeException = assertThrows(AccountConnectionException.class, () -> {
            accountService.connectAccount(connectAccountRequestDto);
        });
        assertEquals(connectAccountExceptionMsg, runtimeException.getMessage());
    }

    /**
     * Validates our connect account method correctly handles invalid retrieval of balance
     */
    @Test
    public void testConnectAccount_PlaidServiceException_RetrieveBalance_Failure() {
        // Arrange
        String plaidServiceExceptionMsg = "Invalid Response Code When Retrieving Balance Via PlaidClient: [404]";
        String connectAccountExceptionMsg = "An error occurred when creating an account: [PlaidServiceException: [" + plaidServiceExceptionMsg + "]]";

        // Mock
        when(plaidService.exchangeToken(connectAccountRequestDto.getPublicToken())).thenThrow(new PlaidServiceException(plaidServiceExceptionMsg));

        // Act & Assert
        AccountConnectionException runtimeException = assertThrows(AccountConnectionException.class, () -> {
            accountService.connectAccount(connectAccountRequestDto);
        });
        assertNotNull(runtimeException);
        assertEquals(connectAccountExceptionMsg, runtimeException.getMessage());
    }

    @Test
    void testReadAll_Successful() {
        // Arrange
        Account accountOne = Account.builder()
                .accountId("123XYZ")
                .validTimes(new ArrayList<>())
                .build();
        AccountVt vt1 = AccountVt.builder()
                .account(accountOne)
                .accountName("Checking")
                .accountType(AccountType.CHECKING)
                .balance(100.0)
                .startDate(TemporalConstants.BEGINNING_OF_TIME)
                .endDate(TemporalConstants.END_OF_TIME)
                .build();
        accountOne.getValidTimes().add(vt1);

        Account accountTwo = Account.builder()
                .accountId("123XYZ")
                .validTimes(new ArrayList<>())
                .build();
        AccountVt vt2 = AccountVt.builder()
                .account(accountTwo)
                .accountName("Checking")
                .accountType(AccountType.CHECKING)
                .balance(100.0)
                .startDate(TemporalConstants.BEGINNING_OF_TIME)
                .endDate(TemporalConstants.END_OF_TIME)
                .build();
        accountTwo.getValidTimes().add(vt2);

        Account accountThree = Account.builder()
                .accountId("123XYZ")
                .validTimes(new ArrayList<>())
                .build();
        AccountVt vt3 = AccountVt.builder()
                .account(accountThree)
                .accountName("Checking")
                .accountType(AccountType.CHECKING)
                .balance(100.0)
                .startDate(TemporalConstants.BEGINNING_OF_TIME)
                .endDate(TemporalConstants.END_OF_TIME)
                .build();
        accountThree.getValidTimes().add(vt3);

        List<Account> expectedAccounts = List.of(accountThree, accountOne, accountTwo);

        User authUser = User.builder()
                .userId(1L)
                .username("auth-user")
                .build();

        // Mock
        when(accountRepository.findByUserUserIdAndAsOf(eq(authUser.getUserId()), any())).thenReturn(expectedAccounts);
        when(userService.getCurrentAuthUser()).thenReturn(authUser);
        when(accountMapper.toResponseDto(any(Account.class), any())).thenAnswer(invocationOnMock -> {
            Account account = invocationOnMock.getArgument(0);
            return AccountResponseDto.builder()
                    .accountId(account.getAccountId())
                    .build();
        });

        // Act
        List<AccountResponseDto> actualAccounts = accountService.getAll(null);

        // Assert
        assertNotNull(actualAccounts);
        assertEquals(3, actualAccounts.size());
        assertTrue(actualAccounts.stream().anyMatch(accountDto -> accountDto.getAccountId().equals(accountOne.getAccountId())));
        assertTrue(actualAccounts.stream().anyMatch(accountDto -> accountDto.getAccountId().equals(accountTwo.getAccountId())));
        assertTrue(actualAccounts.stream().anyMatch(accountDto -> accountDto.getAccountId().equals(accountThree.getAccountId())));
    }

    @Test
    void testReadAll_NoAccounts_Successful() {
        // Arrange
        User user = User.builder()
                .userId(1L)
                .username("auth-user")
                .build();
        // Mock
        when(userService.getCurrentAuthUser()).thenReturn(user);
        when(accountRepository.findByUserUserIdAndAsOf(eq(user.getUserId()), any())).thenReturn(new ArrayList<>());

        // Act
        List<AccountResponseDto> actualAccounts = accountService.getAll(null);

        // Assert
        assertTrue(actualAccounts.isEmpty());
    }

    // ---------------------------------------------------------------------------------------------
    // Updating an Account
    // ---------------------------------------------------------------------------------------------

    /**
     * Syncing passes the live Plaid balance through update(), so it must be the balance that gets stored
     */
    @Test
    void testUpdate_WithBalance_StoresNewBalance() {
        //Arrange
        arrangeActiveAccountWithBalance(5565.51);

        //Act
        accountService.update(UpdateAccountDto.builder().accountId(accountId).balance(0.0).build());

        //Assert
        AccountVt active = effectivityService.getActiveVt(expectedAccount.getValidTimes(), LocalDate.now());
        assertEquals(0.0, active.getBalance());
        assertEquals("Checking", active.getAccountName());
        assertEquals(AccountType.CHECKING, active.getAccountType());
    }

    @Test
    void testUpdate_WithoutBalance_KeepsCurrentBalance() {
        //Arrange
        arrangeActiveAccountWithBalance(5565.51);

        //Act
        accountService.update(UpdateAccountDto.builder().accountId(accountId).accountName("Renamed").build());

        //Assert
        AccountVt active = effectivityService.getActiveVt(expectedAccount.getValidTimes(), LocalDate.now());
        assertEquals(5565.51, active.getBalance());
        assertEquals("Renamed", active.getAccountName());
    }

    private void arrangeActiveAccountWithBalance(double balance) {
        expectedAccount.getValidTimes().add(AccountVt.builder()
                .account(expectedAccount)
                .accountName("Checking")
                .accountType(AccountType.CHECKING)
                .balance(balance)
                .startDate(LocalDate.now().minusMonths(1))
                .endDate(TemporalConstants.END_OF_TIME)
                .build());
        when(accountRepository.findByAccountIdAndAsOf(eq(accountId), any())).thenReturn(Optional.of(expectedAccount));
        when(accountRepository.save(expectedAccount)).thenReturn(expectedAccount);
    }

    // ---------------------------------------------------------------------------------------------
    // Re-authentication (Plaid Link update mode)
    // ---------------------------------------------------------------------------------------------

    @Test
    void testGenerateReauthenticationLinkToken_OwnedAccount_UsesConnectionAccessToken() {
        //Arrange
        LinkToken expected = new LinkToken(LocalDateTime.now(), "update-link-token");

        //Mock
        when(accountRepository.findByAccountIdAndAsOf(eq(accountId), any())).thenReturn(Optional.of(expectedAccount));
        when(userService.getCurrentAuthUser()).thenReturn(User.builder().userId(OWNER_USER_ID).build());
        when(plaidService.generateUpdateModeLinkToken(OWNER_USER_ID, accessToken)).thenReturn(expected);

        //Act
        LinkToken actual = accountService.generateReauthenticationLinkToken(accountId);

        //Assert
        assertEquals(expected, actual);
        verify(plaidService, times(1)).generateUpdateModeLinkToken(OWNER_USER_ID, accessToken);
    }

    /**
     * A user must never be able to obtain an update mode Link Token for someone else's Account
     */
    @Test
    void testGenerateReauthenticationLinkToken_AccountOwnedByAnotherUser_Throws() {
        //Arrange
        expectedAccount.setUser(User.builder().userId(999L).build());
        when(accountRepository.findByAccountIdAndAsOf(eq(accountId), any())).thenReturn(Optional.of(expectedAccount));

        //Act & Assert
        assertThrows(RuntimeException.class, () -> accountService.generateReauthenticationLinkToken(accountId));
        verify(plaidService, never()).generateUpdateModeLinkToken(any(), any());
    }

    @Test
    void testGenerateReauthenticationLinkToken_AccountWithoutConnection_Throws() {
        //Arrange
        expectedAccount.setConnection(null);
        when(accountRepository.findByAccountIdAndAsOf(eq(accountId), any())).thenReturn(Optional.of(expectedAccount));

        //Act & Assert
        assertThrows(RuntimeException.class, () -> accountService.generateReauthenticationLinkToken(accountId));
        verify(plaidService, never()).generateUpdateModeLinkToken(any(), any());
    }

    // ---------------------------------------------------------------------------------------------
    // Completing re-authentication (clears the "needs login" state; does NOT sync)
    // ---------------------------------------------------------------------------------------------

    @Test
    void testCompleteReauthentication_OwnedAccount_MarksConnectionConnectedAndReturnsAccount() {
        //Arrange
        Connection flagged = expectedAccount.getConnection();
        flagged.setConnectionStatus(ConnectionStatus.DISCONNECTED);
        flagged.setErrorCode("ITEM_LOGIN_REQUIRED");

        Connection healthy = Connection.builder().connectionId(flagged.getConnectionId()).connectionStatus(ConnectionStatus.CONNECTED).build();
        AccountResponseDto expectedDto = AccountResponseDto.builder().accountId(accountId).requiresReauth(false).build();
        AccountVt activeVt = AccountVt.builder().account(expectedAccount).accountName("Discover").build();

        //Mock
        doReturn(activeVt).when(effectivityService).getActiveVt(any(), any());
        when(accountRepository.findByAccountIdAndAsOf(eq(accountId), any())).thenReturn(Optional.of(expectedAccount));
        when(connectionService.markConnected(flagged.getConnectionId())).thenReturn(healthy);
        when(accountMapper.toResponseDto(eq(expectedAccount), any())).thenReturn(expectedDto);

        //Act
        AccountResponseDto actual = accountService.completeReauthentication(accountId);

        //Assert
        assertEquals(expectedDto, actual);
        assertFalse(actual.isRequiresReauth());
        assertEquals(healthy, expectedAccount.getConnection());

        //Verify - re-authenticating only updates status; it never talks to Plaid or syncs
        verify(connectionService, times(1)).markConnected(flagged.getConnectionId());
        verifyNoInteractions(plaidService);
        verifyNoInteractions(transactionService);
    }

    /**
     * A user must never be able to change the status of someone else's Account connection
     */
    @Test
    void testCompleteReauthentication_AccountOwnedByAnotherUser_Throws() {
        //Arrange
        expectedAccount.setUser(User.builder().userId(999L).build());
        when(accountRepository.findByAccountIdAndAsOf(eq(accountId), any())).thenReturn(Optional.of(expectedAccount));

        //Act & Assert
        assertThrows(RuntimeException.class, () -> accountService.completeReauthentication(accountId));
        verify(connectionService, never()).markConnected(any());
    }

    @Test
    void testCompleteReauthentication_AccountWithoutConnection_Throws() {
        //Arrange
        expectedAccount.setConnection(null);
        when(accountRepository.findByAccountIdAndAsOf(eq(accountId), any())).thenReturn(Optional.of(expectedAccount));

        //Act & Assert
        assertThrows(RuntimeException.class, () -> accountService.completeReauthentication(accountId));
        verify(connectionService, never()).markConnected(any());
    }
}
