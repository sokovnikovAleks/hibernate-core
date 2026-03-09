package sorokin.java.course.helper;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.function.Function;

@Component
public class DatabaseHelper {

    private final SessionFactory sessionFactory;

    public DatabaseHelper(SessionFactory sessionFactory) {
        this.sessionFactory = sessionFactory;
    }

    public <T> T runInTransaction(Function<Session, T> action) {
        Transaction transaction = null;

        try (Session session = sessionFactory.openSession()) {
            try {
                transaction = session.beginTransaction();

                T result = action.apply(session);

                transaction.commit();
                return result;
            } catch (Exception e) {
                if (transaction != null && transaction.getStatus().canRollback()) {
                    transaction.rollback();
                }
                throw new RuntimeException(e.getMessage());
            }

        }
    }

    public <T> T runInSession(Function<Session, T> action) {

        try (Session session = sessionFactory.openSession()) {
            try {
                return action.apply(session);
            } catch (Exception e) {
                e.printStackTrace();
                throw new RuntimeException(e.getMessage());
            }

        }
    }


}
