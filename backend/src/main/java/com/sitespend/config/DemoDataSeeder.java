package com.sitespend.config;

import com.sitespend.expense.Expense;
import com.sitespend.expense.ExpenseCategory;
import com.sitespend.expense.ExpenseRepository;
import com.sitespend.project.Project;
import com.sitespend.project.ProjectRepository;
import com.sitespend.user.Role;
import com.sitespend.user.User;
import com.sitespend.user.UserRepository;
import java.math.BigDecimal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Loads two demo accounts and sample projects on an empty database so the app can be tried at once. */
@Component
@ConditionalOnProperty(name = "app.seed-demo-data", havingValue = "true")
public class DemoDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    static final String DEMO_PASSWORD = "demo1234";

    private final UserRepository users;
    private final ProjectRepository projects;
    private final ExpenseRepository expenses;
    private final PasswordEncoder encoder;

    public DemoDataSeeder(UserRepository users, ProjectRepository projects, ExpenseRepository expenses,
                          PasswordEncoder encoder) {
        this.users = users;
        this.projects = projects;
        this.expenses = expenses;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (users.count() > 0) {
            return;
        }
        String hash = encoder.encode(DEMO_PASSWORD);
        User manager = users.save(new User("manager@sitespend.dev", hash, "Omar Hassan", Role.SITE_MANAGER));
        users.save(new User("finance@sitespend.dev", hash, "Sara Nabil", Role.FINANCE));

        Project tower = projects.save(new Project("Maadi Residential Tower", "Nile Developments",
                new BigDecimal("250000.00")));
        Project mall = projects.save(new Project("New Capital Retail Fit-out", "Horizon Malls",
                new BigDecimal("80000.00")));

        expenses.save(new Expense(tower, manager, "Rebar delivery, floors 3-5", ExpenseCategory.MATERIALS,
                new BigDecimal("42500.00")));
        expenses.save(new Expense(tower, manager, "Crane rental, 2 weeks", ExpenseCategory.EQUIPMENT,
                new BigDecimal("18000.00")));
        expenses.save(new Expense(mall, manager, "Electrical subcontractor, phase 1", ExpenseCategory.SUBCONTRACTOR,
                new BigDecimal("31000.00")));
        log.info("Seeded demo data: manager@sitespend.dev / finance@sitespend.dev (password {})", DEMO_PASSWORD);
    }
}
