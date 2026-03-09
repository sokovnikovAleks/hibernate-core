package sorokin.java.course.account;

import org.hibernate.Session;
import org.springframework.stereotype.Component;
import sorokin.java.course.helper.DatabaseHelper;
import sorokin.java.course.user.User;


@Component
public class AccountService {

    private final DatabaseHelper databaseHelper;
    private final AccountProperties accountProperties;

    public AccountService(DatabaseHelper databaseHelper, AccountProperties accountProperties) {
        this.databaseHelper = databaseHelper;
        this.accountProperties = accountProperties;
    }

    public Account createAccount(User user) {
        if (user == null) {
            throw new IllegalArgumentException("user must not be null");
        }

        return databaseHelper.runInTransaction(session -> {
            Account newAccount = new Account(user, accountProperties.getDefaultAmount());
            session.persist(newAccount);
            return newAccount;
        });
    }


    public void withdraw(Long fromAccountId, Long amount) {
        validatePositiveAmount(amount);

        databaseHelper.runInTransaction(session -> {
            Account account = findAccountById(session, fromAccountId);
            if (amount > account.getMoneyAmount()) {
                throw new IllegalArgumentException(
                        "insufficient funds on account id=%s, moneyAmount=%s, attempted withdraw=%s"
                                .formatted(account.getId(), account.getMoneyAmount(), amount)
                );
            }
            account.setMoneyAmount(account.getMoneyAmount() - amount);
            return null;
        });

    }

    public void deposit(Long toAccountId, Long amount) {

        validatePositiveAmount(amount);

        databaseHelper.runInTransaction(session -> {
            Account account = findAccountById(session, toAccountId);
            account.setMoneyAmount(account.getMoneyAmount() + amount);
            return null;
        });

    }

    public Account closeAccount(Long accountId) {

        Account account = databaseHelper.runInTransaction(session -> {
            Account accountToClose = findAccountById(session, accountId);
            var user = accountToClose.getUser();
            var userAccounts = user.getAccounts();
            if (userAccounts.size() == 1) {
                throw new IllegalStateException("Can't close the only one account");
            }

            session.remove(accountToClose);

            var accountToTransferMoney = userAccounts.stream()
                    .filter(it -> it.getId() != accountId)
                    .findFirst()
                    .orElseThrow();
            var newAmount = accountToTransferMoney.getMoneyAmount() + accountToClose.getMoneyAmount();
            accountToTransferMoney.setMoneyAmount(newAmount);
            return accountToClose;
        });

        return account;
    }

    public void transfer(Long fromAccountId, Long toAccountId, Long amount) {
        if (fromAccountId.equals(toAccountId)) {
            throw new IllegalArgumentException("source and target account id must be different");
        }

        databaseHelper.runInTransaction(session -> {
            Account accountFrom = findAccountById(session, fromAccountId);
            Account accountTo = findAccountById(session, toAccountId);

            validatePositiveAmount(amount);

            if (amount > accountFrom.getMoneyAmount()) {
                throw new IllegalArgumentException(
                        "insufficient funds on account id=%s, moneyAmount=%s, attempted transfer=%s"
                                .formatted(accountFrom.getId(), accountFrom.getMoneyAmount(), amount)
                );
            }
            accountFrom.setMoneyAmount(accountFrom.getMoneyAmount() - amount);

            Long amountToTransfer = accountTo.getUser().equals(accountFrom.getUser())
                    ? amount
                    : (Long) Math.round(amount * (1 - accountProperties.getTransferCommission()));
            accountTo.setMoneyAmount(accountTo.getMoneyAmount() + amountToTransfer);
            return null;
        });

    }

    private void validatePositiveId(Long id, String fieldName) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException(fieldName + " must be > 0");
        }
    }

    private void validatePositiveAmount(Long amount) {
        if (amount == null || amount <= 0) {
            throw new IllegalArgumentException("amount must be > 0");
        }
    }

    private Account findAccountById(Session session, Long id) {
        validatePositiveId(id, "account id");
        Account account = session.find(Account.class, id);
        if (account == null) {
            throw new IllegalArgumentException("No such account: id=%s".formatted(id));
        }
        return account;
    }
}
