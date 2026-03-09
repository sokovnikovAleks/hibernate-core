package sorokin.java.course.user;

import org.springframework.stereotype.Component;
import sorokin.java.course.account.AccountService;
import sorokin.java.course.helper.DatabaseHelper;

import java.util.*;

@Component
public class UserService {

        private final DatabaseHelper databaseHelper;
        private final AccountService accountService;

    public UserService(DatabaseHelper databaseHelper, AccountService accountService) {
        this.databaseHelper = databaseHelper;
        this.accountService = accountService;
    }

    public User createUser(String login) {
        String normalizedLogin = validateLogin(login);

        if (existsByLogin(login)) {
            throw new IllegalArgumentException("User already exists with login=%s".formatted(normalizedLogin));
        }

        User user = databaseHelper.runInTransaction(session -> {
            User newUser = new User(login);
            session.persist(newUser);
            return newUser;
        });

        accountService.createAccount(user);

        return user;
    }

    public User findUserById(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("user id must be > 0");
        }
        var user = databaseHelper.runInSession(session -> {
            return session.find(User.class, id);
        });
        if (user == null) {
            throw new IllegalArgumentException("No such user with id=%s".formatted(id));
        }
        return (User) user;
    }

    public List<User> findAll() {
        String hql = "SELECT DISTINCT u FROM User u LEFT JOIN FETCH u.accounts";
        List<User> users = databaseHelper.runInSession(session -> {
            return session.createQuery(hql, User.class).getResultList();
        });
        return users;
    }

    private String validateLogin(String login) {
        if (login == null || login.isBlank()) {
            throw new IllegalArgumentException("login must not be blank");
        }
        return login.trim();
    }

    private boolean existsByLogin(String login) {
        return databaseHelper.runInSession(session -> {
            String hql = "SELECT COUNT(u) FROM User u WHERE u.login = :login";

            Long count = session.createQuery(hql, Long.class).setParameter("login", login).getSingleResult();

            return count > 0;
        });
    }


}
