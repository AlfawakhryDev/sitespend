package com.sitespend.config;

import com.sitespend.company.Company;
import com.sitespend.company.CompanyRepository;
import com.sitespend.expense.Expense;
import com.sitespend.expense.ExpenseCategory;
import com.sitespend.expense.ExpenseRepository;
import com.sitespend.expense.ExpenseStatus;
import com.sitespend.project.Project;
import com.sitespend.project.ProjectRepository;
import com.sitespend.user.Role;
import com.sitespend.user.User;
import com.sitespend.user.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fills the public demo company with six months of realistic activity so the dashboard, forecasts and
 * AI features have something to show. Idempotent: it only tops up a demo company with little data, and
 * it never touches companies that real users created.
 */
@Component
@ConditionalOnProperty(name = "app.seed-demo-data", havingValue = "true")
public class DemoDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    static final String DEMO_PASSWORD = "demo1234";
    static final String MANAGER = "manager@sitespend.dev";
    static final String FINANCE = "finance@sitespend.dev";

    private final CompanyRepository companies;
    private final UserRepository users;
    private final ProjectRepository projects;
    private final ExpenseRepository expenses;
    private final PasswordEncoder encoder;

    public DemoDataSeeder(CompanyRepository companies, UserRepository users, ProjectRepository projects,
                          ExpenseRepository expenses, PasswordEncoder encoder) {
        this.companies = companies;
        this.users = users;
        this.projects = projects;
        this.expenses = expenses;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        Company demo = companies.findFirstByDemoTrue()
                .orElseGet(() -> companies.save(new Company("Nile Builders (demo)", true)));
        String hash = encoder.encode(DEMO_PASSWORD);
        User manager = users.findByEmailIgnoreCase(MANAGER)
                .orElseGet(() -> users.save(new User(demo, MANAGER, hash, "Omar Hassan", Role.SITE_MANAGER)));
        User finance = users.findByEmailIgnoreCase(FINANCE)
                .orElseGet(() -> users.save(new User(demo, FINANCE, hash, "Sara Nabil", Role.FINANCE)));

        int existing = expenses.findByProjectCompanyIdOrderByExpenseDateDescIdDesc(demo.getId(), PageRequest.of(0, 20))
                .size();
        if (existing >= 15) {
            return;
        }

        List<Project> current = projects.findByCompanyIdOrderByCreatedAtDesc(demo.getId());
        Project tower = project(demo, current, "Maadi Residential Tower", "Nile Developments", "Maadi, Cairo", "250000");
        Project mall = project(demo, current, "New Capital Retail Fit-out", "Horizon Malls", "New Administrative Capital",
                "80000");
        Project villas = project(demo, current, "Sheikh Zayed Villas, Phase 2", "Palm Hills Developments",
                "Sheikh Zayed City", "400000");

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        for (int month = 5; month >= 1; month--) {
            LocalDate base = today.minusMonths(month);
            add(tower, manager, finance, "Rebar, floors " + (12 - 2 * month) + "-" + (13 - 2 * month), "Ezz Steel",
                    ExpenseCategory.MATERIALS, 9800 + month * 420, base.withDayOfMonth(4), true);
            add(tower, manager, finance, "Site labour, two weeks", "Al Ahram Labor Co.", ExpenseCategory.LABOR,
                    7200 + month * 150, base.withDayOfMonth(15), true);
            add(tower, manager, finance, "Cement, 40 tonnes", "Suez Cement", ExpenseCategory.MATERIALS,
                    5400 + month * 90, base.withDayOfMonth(22), true);
            add(mall, manager, finance, "Shopfront glazing", "Delta Glass", ExpenseCategory.SUBCONTRACTOR,
                    5200 + month * 110, base.withDayOfMonth(9), true);
        }
        add(tower, manager, finance, "Crane rental, 2 weeks", "Cairo Crane Rentals", ExpenseCategory.EQUIPMENT,
                18000, today.minusDays(20), true);
        add(tower, manager, finance, "Rebar delivery, floors 11-12", "Ezz Steel", ExpenseCategory.MATERIALS, 12400,
                today.minusDays(9), true);
        add(mall, manager, finance, "Electrical subcontractor, phase 2", "El Sewedy Electric",
                ExpenseCategory.SUBCONTRACTOR, 14500, today.minusDays(18), true);
        add(mall, manager, finance, "HVAC ducting", "Arabian Air", ExpenseCategory.SUBCONTRACTOR, 16800,
                today.minusDays(6), true);
        add(villas, manager, finance, "Excavation, plots 1-6", "Delta Earthworks", ExpenseCategory.SUBCONTRACTOR, 26000,
                today.minusDays(25), true);
        add(villas, manager, finance, "Survey and soil tests", "GeoTech Egypt", ExpenseCategory.OTHER, 8500,
                today.minusDays(40), true);

        // Waiting for review: one ordinary, one large, one exact duplicate of last week's rebar delivery.
        add(villas, manager, finance, "Concrete pour, foundations plot 1", "Suez Cement", ExpenseCategory.MATERIALS,
                11200, today.minusDays(2), false);
        add(mall, manager, finance, "Lighting fixtures, ground floor", "Arabian Electric", ExpenseCategory.MATERIALS,
                6900, today.minusDays(1), false);
        Expense dup = add(tower, manager, finance, "Rebar delivery, floors 11-12", "Ezz Steel",
                ExpenseCategory.MATERIALS, 12400, today.minusDays(8), false);
        dup.flag("high", "Possible duplicate: same vendor and amount as an approved expense 1 day earlier");

        log.info("Demo company topped up with sample activity ({} / {}, password {})", MANAGER, FINANCE, DEMO_PASSWORD);
    }

    private Project project(Company demo, List<Project> current, String name, String client, String location,
                            String budget) {
        return current.stream().filter(p -> p.getName().equals(name)).findFirst()
                .orElseGet(() -> projects.save(new Project(demo, name, client, location, new BigDecimal(budget))));
    }

    private Expense add(Project project, User submitter, User reviewer, String description, String vendor,
                        ExpenseCategory category, int amount, LocalDate date, boolean approve) {
        BigDecimal value = BigDecimal.valueOf(amount).setScale(2);
        Expense expense = expenses.save(new Expense(project, submitter, description, category, value, vendor, date,
                null));
        if (approve) {
            BigDecimal approved = expenses.sumAmount(project.getId(), ExpenseStatus.APPROVED);
            if (approved.add(value).compareTo(project.getBudget()) <= 0) {
                expense.approve(reviewer);
                expenses.flush();
            }
        }
        return expense;
    }
}
