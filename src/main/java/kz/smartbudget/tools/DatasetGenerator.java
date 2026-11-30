package kz.smartbudget.tools;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import kz.smartbudget.model.Flow;
import kz.smartbudget.model.Iban;

/**
 * Writes synthetic, deliberately dirty bank statements plus {@code dataset-truth.json} with the exact answers.
 * Same seed, same bytes. Dates use dd.MM.yyyy, yyyy-MM-dd or dd/MM/yyyy (day first, never month first).
 */
public final class DatasetGenerator {

    public enum Defect {
        EMPTY_ROW, BAD_DATE, BAD_AMOUNT, BAD_CURRENCY, MISSING_MERCHANT, WRONG_COLUMNS, REPEATED_HEADER,
        DUPLICATE_REFERENCE
    }

    /**
     * CSV and JSON are one person's spending, each in its own year with its own one-off merchants, so loading both
     * never produces overlapping subscriptions or a one-off merchant seen twice. BUSINESS is a CSV of three branches.
     */
    public enum Format {
        CSV("messy.csv", "CSV-", 0, List.of("Sunlight", "Air Astana", "Booking.com", "Navat")),
        JSON("messy.json", "JSN-", 1, List.of("Tiffany", "Emirates", "Hilton Almaty", "Ritz Grill")),
        BUSINESS("business.csv", "BIZ-", 0, List.of());

        private final String fileName;
        private final String referencePrefix;
        private final int yearsBack;
        private final List<String> oneOffMerchants;

        Format(String fileName, String referencePrefix, int yearsBack, List<String> oneOffMerchants) {
            this.fileName = fileName;
            this.referencePrefix = referencePrefix;
            this.yearsBack = yearsBack;
            this.oneOffMerchants = oneOffMerchants;
        }

        Map<Defect, Integer> defectPlan() {
            Map<Defect, Integer> plan = new EnumMap<>(Defect.class);
            switch (this) {
                case CSV -> {
                    plan.put(Defect.EMPTY_ROW, 150);
                    plan.put(Defect.BAD_DATE, 120);
                    plan.put(Defect.BAD_AMOUNT, 120);
                    plan.put(Defect.BAD_CURRENCY, 60);
                    plan.put(Defect.MISSING_MERCHANT, 60);
                    plan.put(Defect.WRONG_COLUMNS, 80);
                    plan.put(Defect.REPEATED_HEADER, 5);
                    plan.put(Defect.DUPLICATE_REFERENCE, 100);
                }
                case JSON -> {
                    plan.put(Defect.EMPTY_ROW, 30);
                    plan.put(Defect.BAD_DATE, 30);
                    plan.put(Defect.BAD_AMOUNT, 30);
                    plan.put(Defect.BAD_CURRENCY, 15);
                    plan.put(Defect.MISSING_MERCHANT, 15);
                    plan.put(Defect.DUPLICATE_REFERENCE, 25);
                }
                case BUSINESS -> {
                    plan.put(Defect.EMPTY_ROW, 10);
                    plan.put(Defect.BAD_DATE, 10);
                    plan.put(Defect.BAD_AMOUNT, 10);
                    plan.put(Defect.MISSING_MERCHANT, 5);
                    plan.put(Defect.DUPLICATE_REFERENCE, 10);
                }
            }
            return plan;
        }
    }

    /** One branch's tenge totals as the statement holds them; {@code expensesKzt} excludes {@code taxesKzt}. */
    public record BranchTotals(String name, BigDecimal incomeKzt, BigDecimal expensesKzt, BigDecimal taxesKzt) {
    }

    /** {@code branchesByIban} is empty for the personal statements. */
    public record GeneratedDataset(
            Format format,
            String content,
            int totalRows,
            int expectedAccepted,
            Map<Defect, Integer> expectedRejected,
            List<String> recurringMerchants,
            List<String> anomalyReferences,
            Map<String, BranchTotals> branchesByIban) {
    }

    private record Shop(String name, String currency, int minKzt, int maxKzt, int weight) {
    }

    private record MonthlyPayment(String merchant, String currency, BigDecimal amount, int dayOfMonth) {
    }

    /** {@code salesScale} multiplies sales, salaries and supplies; rent is fixed per branch. */
    private record Branch(String name, double salesScale, int rentKzt) {
    }

    private record StatementLine(String reference, LocalDate date, String iban, Flow flow, BigDecimal amount,
                                 String currency, String merchant) {
    }

    private static final LocalDate BASE_FIRST_DAY = LocalDate.of(2025, 11, 1);
    private static final LocalDate BASE_LAST_DAY = LocalDate.of(2026, 10, 31);
    private static final String BANK_CODE = "125";
    private static final int DOUBLE_CHARGES = 8;
    private static final List<String> HEADER =
            List.of("reference", "date", "account", "amount", "currency", "merchant");
    private static final int DATE_FIELD = 1;
    private static final int AMOUNT_FIELD = 3;
    private static final int CURRENCY_FIELD = 4;
    private static final int MERCHANT_FIELD = 5;
    private static final Pattern PLAIN_NUMBER = Pattern.compile("-?\\d+(\\.\\d+)?");
    private static final List<String> BAD_DATES = List.of("2026-13-45", "31.02.2026", "", "вчера", "32/01/2026");
    private static final List<String> BAD_AMOUNTS = List.of("abc", "", "12.5.3", "--");
    private static final List<String> BAD_CURRENCIES = List.of("XXX", "", "???");

    private static final Map<String, BigDecimal> KZT_PER_UNIT = Map.of(
            "KZT", BigDecimal.ONE,
            "USD", new BigDecimal("520"),
            "EUR", new BigDecimal("600"),
            "RUB", new BigDecimal("6.2"));
    private static final Map<String, List<String>> CURRENCY_SPELLINGS = Map.of(
            "KZT", List.of("KZT", "kzt", "₸"),
            "USD", List.of("USD", "usd", "$"),
            "EUR", List.of("EUR", "€", "eur"),
            "RUB", List.of("RUB", "₽", "руб"));

    private static final List<Shop> SHOPS = List.of(
            new Shop("Magnum", "KZT", 2500, 35000, 18),
            new Shop("Small", "KZT", 2000, 25000, 14),
            new Shop("Galmart", "KZT", 3000, 30000, 8),
            new Shop("Anvar", "KZT", 1500, 12000, 5),
            new Shop("Green", "KZT", 2000, 20000, 5),
            new Shop("Dodo Pizza", "KZT", 3000, 12000, 6),
            new Shop("Burger King", "KZT", 2500, 8000, 5),
            new Shop("Line Brew", "KZT", 3500, 14000, 4),
            new Shop("Del Papa", "KZT", 5000, 20000, 3),
            new Shop("Glovo", "KZT", 3000, 15000, 8),
            new Shop("Wolt", "KZT", 3000, 14000, 4),
            new Shop("Yandex Go", "KZT", 900, 5000, 14),
            new Shop("inDrive", "KZT", 800, 4500, 8),
            new Shop("Onay", "KZT", 2000, 5000, 3),
            new Shop("Helios", "KZT", 8000, 25000, 5),
            new Shop("Sinooil", "KZT", 8000, 25000, 4),
            new Shop("Europharma", "KZT", 1500, 18000, 5),
            new Shop("Sadykhan", "KZT", 1500, 15000, 3),
            new Shop("Invivo Lab", "KZT", 6000, 30000, 1),
            new Shop("Kaspi Magazin", "KZT", 5000, 120000, 5),
            new Shop("Technodom", "KZT", 10000, 180000, 2),
            new Shop("Sulpak", "KZT", 8000, 150000, 2),
            new Shop("Mechta", "KZT", 6000, 120000, 2),
            new Shop("Zara", "KZT", 15000, 90000, 2),
            new Shop("Wildberries", "RUB", 2500, 30000, 6),
            new Shop("Ozon", "RUB", 2500, 30000, 3),
            new Shop("Lamoda", "KZT", 8000, 60000, 2),
            new Shop("Kinopark", "KZT", 2500, 8000, 3),
            new Shop("Chaplin Cinemas", "KZT", 2000, 7000, 2),
            new Shop("Steam", "USD", 2000, 15000, 2));
    private static final int TOTAL_SHOP_WEIGHT = SHOPS.stream().mapToInt(Shop::weight).sum();

    private static final List<MonthlyPayment> MONTHLY_PAYMENTS = List.of(
            new MonthlyPayment("Beeline", "KZT", new BigDecimal("4500"), 5),
            new MonthlyPayment("Kazakhtelecom", "KZT", new BigDecimal("7200"), 10),
            new MonthlyPayment("Yandex Plus", "KZT", new BigDecimal("1990"), 15),
            new MonthlyPayment("Fitness Zone", "KZT", new BigDecimal("18000"), 1),
            new MonthlyPayment("Netflix", "USD", new BigDecimal("4.99"), 20),
            new MonthlyPayment("Apple iCloud", "USD", new BigDecimal("2.99"), 12));
    private static final String WEEKLY_MERCHANT = "Aqua Delivery";
    private static final BigDecimal WEEKLY_AMOUNT_KZT = new BigDecimal("1500");

    private static final List<Branch> BRANCHES = List.of(
            new Branch("Алматы, пр. Абая 52", 1.0, 900_000),
            new Branch("Астана, ул. Кабанбай батыра 11", 0.8, 750_000),
            new Branch("Шымкент, ул. Тауке хана 40", 0.55, 600_000));
    private static final String SIMPLIFIED_TAX_MERCHANT = "УГД: налог по упрощённой декларации";
    private static final String PAYROLL_TAX_MERCHANT = "КГД: ИПН и социальный налог";
    private static final Set<String> TAX_MERCHANTS = Set.of(SIMPLIFIED_TAX_MERCHANT, PAYROLL_TAX_MERCHANT);
    private static final BigDecimal SIMPLIFIED_TAX_RATE = new BigDecimal("0.04");
    private static final BigDecimal PAYROLL_TAX_RATE = new BigDecimal("0.20");
    private static final int TAX_PAYMENT_DAY = 25;
    private static final String LOAN_REPAYMENT_MERCHANT = "Halyk Bank: погашение кредита";
    private static final LocalDate LOAN_ISSUED_ON = LocalDate.of(2025, 10, 15);
    /** Annuity of 12 000 000 ₸ at 18% a year over 24 months, the loan the Almaty branch repays. */
    private static final BigDecimal LOAN_PAYMENT_KZT = new BigDecimal("599089.22");

    private final Random random;
    private final List<String> ibans;
    private Format format = Format.CSV;
    private LocalDate firstDay = BASE_FIRST_DAY;
    private LocalDate lastDay = BASE_LAST_DAY;
    private int nextReferenceNumber = 1;

    public DatasetGenerator(long seed) {
        this.random = new Random(seed);
        this.ibans = List.of(newIban(), newIban());
    }

    public static void main(String[] args) throws IOException {
        Path outputDirectory = Path.of(args.length > 0 ? args[0] : "src/main/resources/datasets");
        Files.createDirectories(outputDirectory);
        DatasetGenerator generator = new DatasetGenerator(20260101L);
        GeneratedDataset csv = generator.generate(Format.CSV, 6000);
        GeneratedDataset json = generator.generate(Format.JSON, 1500);
        GeneratedDataset business = generator.generateBusiness();
        List<GeneratedDataset> datasets = List.of(csv, json, business);
        datasets.forEach(dataset -> writeFile(outputDirectory.resolve(dataset.format().fileName), dataset.content()));
        writeFile(outputDirectory.resolve("dataset-truth.json"), renderTruth(datasets));
        writeFile(outputDirectory.resolveSibling("branches.json"), renderBranchNames(business));
        System.out.println("Wrote " + datasets.stream().mapToInt(GeneratedDataset::totalRows).sum() + " rows to "
                + outputDirectory);
    }

    public GeneratedDataset generate(Format format, int totalRows) {
        if (format == Format.BUSINESS) {
            throw new IllegalArgumentException("Business rows follow the calendar; call generateBusiness()");
        }
        start(format);
        int cleanCount = totalRows - format.defectPlan().values().stream().mapToInt(Integer::intValue).sum();

        List<StatementLine> injected = createInjectedAnomalies();
        List<StatementLine> monthly = createMonthlyPayments();
        List<StatementLine> weekly = createWeeklyPayments();
        int everydayCount = cleanCount - injected.size() - monthly.size() - weekly.size() - DOUBLE_CHARGES;
        List<StatementLine> everyday = createEverydayPurchases(everydayCount);
        List<StatementLine> doubled = createDoubleCharges(everyday);

        List<StatementLine> clean = Stream.of(everyday, injected, monthly, weekly, doubled)
                .flatMap(List::stream).toList();
        List<String> recurringMerchants = Stream.concat(monthly.stream(), weekly.stream())
                .map(StatementLine::merchant).distinct().toList();
        List<String> anomalyReferences = Stream.concat(injected.stream(), doubled.stream())
                .map(StatementLine::reference).toList();
        return assemble(clean, recurringMerchants, anomalyReferences, Map.of());
    }

    public GeneratedDataset generateBusiness() {
        start(Format.BUSINESS);
        List<String> branchIbans = BRANCHES.stream().map(branch -> newIban()).toList();
        Map<String, List<StatementLine>> linesByIban = new LinkedHashMap<>();
        IntStream.range(0, BRANCHES.size()).forEach(index ->
                linesByIban.put(branchIbans.get(index), createBranchLines(branchIbans.get(index), BRANCHES.get(index))));
        linesByIban.merge(branchIbans.get(0), createLoanRepayments(branchIbans.get(0)),
                (branchLines, repayments) -> Stream.concat(branchLines.stream(), repayments.stream()).toList());
        Map<String, BranchTotals> branchesByIban = new LinkedHashMap<>();
        IntStream.range(0, BRANCHES.size()).forEach(index -> branchesByIban.put(branchIbans.get(index),
                totalsOf(BRANCHES.get(index).name(), linesByIban.get(branchIbans.get(index)))));
        List<StatementLine> clean = linesByIban.values().stream().flatMap(List::stream).toList();
        return assemble(clean, List.of(), List.of(), branchesByIban);
    }

    private void start(Format format) {
        this.format = format;
        firstDay = BASE_FIRST_DAY.minusYears(format.yearsBack);
        lastDay = BASE_LAST_DAY.minusYears(format.yearsBack);
        nextReferenceNumber = 1;
    }

    private GeneratedDataset assemble(List<StatementLine> clean, List<String> recurringMerchants,
                                      List<String> anomalyReferences, Map<String, BranchTotals> branchesByIban) {
        Map<Defect, Integer> plan = format.defectPlan();
        List<List<String>> cleanRows = clean.stream()
                .sorted(Comparator.comparing(StatementLine::date).thenComparing(StatementLine::reference))
                .map(this::renderNoisy)
                .toList();
        List<List<String>> rows = new ArrayList<>(cleanRows);
        plan.forEach((defect, count) -> IntStream.range(0, count)
                .forEach(index -> rows.add(random.nextInt(rows.size() + 1), createDefectRow(defect, cleanRows))));
        return new GeneratedDataset(format, renderFile(rows), rows.size(), cleanRows.size(), plan,
                recurringMerchants, anomalyReferences, branchesByIban);
    }

    private List<StatementLine> createInjectedAnomalies() {
        return List.of(
                injected("Technodom", "KZT", "890000", inPeriod(2026, 1, 14)),
                injected("Sulpak", "KZT", "1250000", inPeriod(2026, 3, 2)),
                injected(format.oneOffMerchants.get(0), "KZT", "640000", inPeriod(2026, 2, 13)),
                injected(format.oneOffMerchants.get(1), "KZT", "780000", inPeriod(2026, 7, 21)),
                injected(format.oneOffMerchants.get(2), "EUR", "1450.00", inPeriod(2026, 8, 2)),
                injected(format.oneOffMerchants.get(3), "KZT", "285000", inPeriod(2026, 5, 9)),
                injected("Kaspi Magazin", "KZT", "960000", inPeriod(2026, 10, 3)),
                injected("Steam", "USD", "1899.00", inPeriod(2026, 4, 11)),
                injected("Mechta", "KZT", "735000", inPeriod(2026, 6, 18)),
                injected("Helios", "KZT", "310000", inPeriod(2026, 9, 9)),
                injected("Europharma", "KZT", "415000", inPeriod(2026, 2, 27)),
                injected("Dodo Pizza", "KZT", "198000", inPeriod(2026, 10, 24)));
    }

    /** A date written for the CSV year, moved into this format's year. */
    private LocalDate inPeriod(int year, int month, int day) {
        return LocalDate.of(year, month, day).minusYears(format.yearsBack);
    }

    private StatementLine injected(String merchant, String currency, String amount, LocalDate date) {
        return expense(date, pickIban(), new BigDecimal(amount), currency, merchant);
    }

    private List<StatementLine> createMonthlyPayments() {
        return MONTHLY_PAYMENTS.stream()
                .flatMap(payment -> IntStream.range(0, 12).mapToObj(month -> {
                    LocalDate scheduled = firstDay.plusMonths(month).withDayOfMonth(payment.dayOfMonth());
                    LocalDate booked = clampToPeriod(scheduled.plusDays(random.nextInt(3) - 1));
                    return expense(booked, pickIban(), payment.amount(), payment.currency(), payment.merchant());
                }))
                .toList();
    }

    private List<StatementLine> createWeeklyPayments() {
        return Stream.iterate(firstDay.plusDays(2), date -> !date.isAfter(lastDay), date -> date.plusDays(7))
                .map(date -> expense(date, ibans.get(0), WEEKLY_AMOUNT_KZT, "KZT", WEEKLY_MERCHANT))
                .toList();
    }

    private List<StatementLine> createEverydayPurchases(int count) {
        return IntStream.range(0, count).mapToObj(index -> createRandomPurchase(randomDate())).toList();
    }

    private StatementLine createRandomPurchase(LocalDate date) {
        Shop shop = pickShop();
        double skew = random.nextDouble();
        long kzt = Math.round((shop.minKzt() + (shop.maxKzt() - shop.minKzt()) * skew * skew) / 10.0) * 10;
        BigDecimal amount = BigDecimal.valueOf(kzt)
                .divide(KZT_PER_UNIT.get(shop.currency()), 2, RoundingMode.HALF_UP);
        return expense(date, pickIban(), amount, shop.currency(), shop.name());
    }

    private List<StatementLine> createDoubleCharges(List<StatementLine> everyday) {
        List<StatementLine> candidates = everyday.stream()
                .filter(purchase -> purchase.currency().equals("KZT"))
                .filter(purchase -> purchase.amount().compareTo(new BigDecimal("3000")) >= 0)
                .collect(Collectors.toCollection(ArrayList::new));
        Collections.shuffle(candidates, random);
        return candidates.stream().limit(DOUBLE_CHARGES)
                .map(original -> expense(clampToPeriod(original.date().plusDays(random.nextInt(2))),
                        original.iban(), original.amount(), original.currency(), original.merchant()))
                .toList();
    }

    /** Daily card sales, QR sales three days a week, monthly rent, salaries and power, weekly supplies, taxes. */
    private List<StatementLine> createBranchLines(String iban, Branch branch) {
        List<StatementLine> sales = days()
                .flatMap(day -> Stream.concat(
                        Stream.of(income(day, iban, scaled(250_000, 600_000, branch), "Kaspi Pay")),
                        Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY).contains(day.getDayOfWeek())
                                ? Stream.of(income(day, iban, scaled(50_000, 150_000, branch), "Halyk QR"))
                                : Stream.empty()))
                .toList();
        BigDecimal salary = scaled(1_200_000, 1_200_000, branch);
        List<StatementLine> monthly = IntStream.range(0, 12).boxed().flatMap(month -> {
            LocalDate monthStart = firstDay.plusMonths(month);
            return Stream.of(
                    expense(monthStart, iban, BigDecimal.valueOf(branch.rentKzt()), "KZT", "ТОО Арендодатель ТРЦ"),
                    expense(monthStart.withDayOfMonth(5), iban, salary, "KZT", "Зарплата сотрудникам"),
                    expense(monthStart.withDayOfMonth(20), iban, salary, "KZT", "Зарплата сотрудникам"),
                    expense(monthStart.withDayOfMonth(12), iban, scaled(90_000, 150_000, branch), "KZT",
                            "Энергосбыт"));
        }).toList();
        List<StatementLine> supplies = days()
                .filter(day -> day.getDayOfWeek() == DayOfWeek.TUESDAY)
                .map(day -> expense(day, iban, scaled(1_200_000, 1_800_000, branch), "KZT", "ТОО Food Supplier"))
                .toList();
        List<StatementLine> taxes = createTaxPayments(iban, sales, salary);
        return Stream.of(sales, monthly, supplies, taxes).flatMap(List::stream).toList();
    }

    /** Monthly on the loan's issue day, from the month after issue to the end of the period. */
    private List<StatementLine> createLoanRepayments(String iban) {
        return Stream.iterate(LOAN_ISSUED_ON.plusMonths(1), date -> !date.isAfter(lastDay), date -> date.plusMonths(1))
                .map(date -> expense(date, iban, LOAN_PAYMENT_KZT, "KZT", LOAN_REPAYMENT_MERCHANT))
                .toList();
    }

    /** A month's taxes are paid on the 25th of the next month, so the last month's taxes fall outside the period. */
    private List<StatementLine> createTaxPayments(String iban, List<StatementLine> sales, BigDecimal salary) {
        Map<YearMonth, BigDecimal> salesByMonth = sales.stream().collect(Collectors.groupingBy(
                line -> YearMonth.from(line.date()), TreeMap::new,
                Collectors.reducing(BigDecimal.ZERO, StatementLine::amount, BigDecimal::add)));
        BigDecimal payrollTax = wholeTenge(salary.multiply(BigDecimal.TWO).multiply(PAYROLL_TAX_RATE));
        return salesByMonth.entrySet().stream()
                .map(entry -> Map.entry(entry.getKey().plusMonths(1).atDay(TAX_PAYMENT_DAY), entry.getValue()))
                .filter(entry -> !entry.getKey().isAfter(lastDay))
                .flatMap(entry -> Stream.of(
                        expense(entry.getKey(), iban, wholeTenge(entry.getValue().multiply(SIMPLIFIED_TAX_RATE)),
                                "KZT", SIMPLIFIED_TAX_MERCHANT),
                        expense(entry.getKey(), iban, payrollTax, "KZT", PAYROLL_TAX_MERCHANT)))
                .toList();
    }

    private static BranchTotals totalsOf(String name, List<StatementLine> lines) {
        return new BranchTotals(name,
                sum(lines.stream().filter(line -> line.flow() == Flow.INCOME)),
                sum(lines.stream().filter(line -> line.flow() == Flow.EXPENSE)
                        .filter(line -> !TAX_MERCHANTS.contains(line.merchant()))),
                sum(lines.stream().filter(line -> TAX_MERCHANTS.contains(line.merchant()))));
    }

    private static BigDecimal sum(Stream<StatementLine> lines) {
        return lines.map(StatementLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2);
    }

    private Stream<LocalDate> days() {
        return Stream.iterate(firstDay, day -> !day.isAfter(lastDay), day -> day.plusDays(1));
    }

    /** A random amount between the bounds times the branch size, rounded to 10 tenge. */
    private BigDecimal scaled(int minKzt, int maxKzt, Branch branch) {
        double raw = (minKzt + (maxKzt - minKzt) * random.nextDouble()) * branch.salesScale();
        return BigDecimal.valueOf(Math.round(raw / 10.0) * 10L).setScale(2);
    }

    private static BigDecimal wholeTenge(BigDecimal amount) {
        return amount.setScale(0, RoundingMode.HALF_UP).setScale(2);
    }

    private StatementLine expense(LocalDate date, String iban, BigDecimal amount, String currency, String merchant) {
        return new StatementLine(newReference(), date, iban, Flow.EXPENSE, amount, currency, merchant);
    }

    private StatementLine income(LocalDate date, String iban, BigDecimal amount, String payer) {
        return new StatementLine(newReference(), date, iban, Flow.INCOME, amount, "KZT", payer);
    }

    private List<String> renderNoisy(StatementLine line) {
        return List.of(
                line.reference(),
                formatDate(line.date()),
                formatIban(line.iban()),
                formatAmount(line),
                formatCurrency(line.currency()),
                formatMerchant(line.merchant()));
    }

    /** Built from a copy of a clean row under a fresh reference, so only the planted defect makes it fail. */
    private List<String> createDefectRow(Defect defect, List<List<String>> cleanRows) {
        if (defect == Defect.DUPLICATE_REFERENCE) {
            return cleanRows.get(random.nextInt(cleanRows.size()));
        }
        if (defect == Defect.REPEATED_HEADER) {
            return HEADER;
        }
        if (defect == Defect.EMPTY_ROW) {
            boolean blankLine = format != Format.JSON && random.nextBoolean();
            return blankLine ? List.of() : List.of("", "", "", "", "", "");
        }
        List<String> row = new ArrayList<>(cleanRows.get(random.nextInt(cleanRows.size())));
        row.set(0, newReference());
        switch (defect) {
            case BAD_DATE -> row.set(DATE_FIELD, pick(BAD_DATES));
            case BAD_AMOUNT -> row.set(AMOUNT_FIELD, pick(BAD_AMOUNTS));
            case BAD_CURRENCY -> row.set(CURRENCY_FIELD, pick(BAD_CURRENCIES));
            case MISSING_MERCHANT -> row.set(MERCHANT_FIELD, "");
            case WRONG_COLUMNS -> {
                if (random.nextBoolean()) {
                    return row.subList(0, 4);
                }
                row.add("extra");
                row.add("fields");
            }
            default -> throw new IllegalStateException("Unhandled defect " + defect);
        }
        return row;
    }

    private String formatDate(LocalDate date) {
        if (format == Format.JSON && random.nextInt(10) < 8) {
            return date.format(DateTimeFormatter.ISO_LOCAL_DATE);
        }
        return switch (random.nextInt(3)) {
            case 0 -> date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
            case 1 -> date.format(DateTimeFormatter.ISO_LOCAL_DATE);
            default -> date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        };
    }

    private String formatIban(String iban) {
        if (random.nextInt(5) != 0) {
            return iban;
        }
        return IntStream.range(0, iban.length() / 4)
                .mapToObj(group -> iban.substring(group * 4, group * 4 + 4))
                .collect(Collectors.joining(" "));
    }

    /** Income is written bare or with a plus, as banks do; an expense always carries the minus. */
    private String formatAmount(StatementLine line) {
        String sign = line.flow() == Flow.EXPENSE ? "-" : random.nextInt(10) < 3 ? "+" : "";
        String plain = line.amount().setScale(2, RoundingMode.HALF_UP).toPlainString();
        if (random.nextInt(4) != 0) {
            return sign + plain;
        }
        String[] parts = plain.split("\\.");
        String groupSeparator = random.nextBoolean() ? " " : " ";
        return sign + groupThousands(parts[0], groupSeparator) + "," + parts[1];
    }

    private String groupThousands(String digits, String separator) {
        StringBuilder grouped = new StringBuilder(digits);
        for (int position = digits.length() - 3; position > 0; position -= 3) {
            grouped.insert(position, separator);
        }
        return grouped.toString();
    }

    private String formatCurrency(String currency) {
        List<String> spellings = CURRENCY_SPELLINGS.get(currency);
        return random.nextInt(10) < 7 ? spellings.get(0) : pick(spellings);
    }

    private String formatMerchant(String merchant) {
        return switch (random.nextInt(25)) {
            case 0, 1 -> merchant.toUpperCase(Locale.ROOT);
            case 2 -> merchant.toLowerCase(Locale.ROOT);
            case 3, 4 -> "  " + merchant + " ";
            default -> merchant;
        };
    }

    private String renderFile(List<List<String>> rows) {
        return switch (format) {
            case CSV, BUSINESS -> Stream.concat(Stream.of(String.join(",", HEADER)),
                            rows.stream().map(this::renderCsvRow))
                    .collect(Collectors.joining("\n", "", "\n"));
            case JSON -> rows.stream().map(this::renderJsonRow)
                    .collect(Collectors.joining(",\n  ", "[\n  ", "\n]\n"));
        };
    }

    private String renderCsvRow(List<String> fields) {
        return fields.stream().map(DatasetGenerator::quoteCsvField).collect(Collectors.joining(","));
    }

    private static String quoteCsvField(String field) {
        boolean needsQuotes = field.contains(",") || field.contains("\"");
        return needsQuotes ? "\"" + field.replace("\"", "\"\"") + "\"" : field;
    }

    private String renderJsonRow(List<String> fields) {
        if (fields.stream().allMatch(String::isBlank)) {
            return "{}";
        }
        String amount = fields.get(AMOUNT_FIELD);
        boolean emitAsNumber = PLAIN_NUMBER.matcher(amount).matches() && random.nextInt(10) < 7;
        String merchant = fields.get(MERCHANT_FIELD);
        return "{\"reference\":" + jsonString(fields.get(0))
                + ",\"date\":" + jsonString(fields.get(DATE_FIELD))
                + ",\"account\":" + jsonString(fields.get(2))
                + ",\"amount\":" + (emitAsNumber ? amount : jsonString(amount))
                + ",\"currency\":" + jsonString(fields.get(CURRENCY_FIELD))
                + ",\"merchant\":" + (merchant.isEmpty() ? "null" : jsonString(merchant)) + "}";
    }

    private static String jsonString(String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static String renderTruth(List<GeneratedDataset> datasets) {
        return datasets.stream().map(dataset -> {
            String rejected = dataset.expectedRejected().entrySet().stream()
                    .map(entry -> jsonString(entry.getKey().name()) + ":" + entry.getValue())
                    .collect(Collectors.joining(",", "{", "}"));
            return "  " + jsonString(dataset.format().fileName) + ": {\n"
                    + "    \"totalRows\": " + dataset.totalRows() + ",\n"
                    + "    \"expectedAccepted\": " + dataset.expectedAccepted() + ",\n"
                    + "    \"expectedRejected\": " + rejected + ",\n"
                    + "    \"recurringMerchants\": " + jsonList(dataset.recurringMerchants()) + ",\n"
                    + "    \"anomalyReferences\": " + jsonList(dataset.anomalyReferences()) + ",\n"
                    + "    \"branches\": " + renderBranchTotals(dataset.branchesByIban()) + "\n  }";
        }).collect(Collectors.joining(",\n", "{\n", "\n}\n"));
    }

    private static String renderBranchTotals(Map<String, BranchTotals> branchesByIban) {
        return branchesByIban.entrySet().stream()
                .map(entry -> "\n      " + jsonString(entry.getKey()) + ": {\"name\": "
                        + jsonString(entry.getValue().name())
                        + ", \"incomeKzt\": " + jsonString(entry.getValue().incomeKzt().toPlainString())
                        + ", \"expensesKzt\": " + jsonString(entry.getValue().expensesKzt().toPlainString())
                        + ", \"taxesKzt\": " + jsonString(entry.getValue().taxesKzt().toPlainString()) + "}")
                .collect(Collectors.joining(",", "{", branchesByIban.isEmpty() ? "}" : "\n    }"));
    }

    private static String renderBranchNames(GeneratedDataset business) {
        return business.branchesByIban().entrySet().stream()
                .map(entry -> "  " + jsonString(entry.getKey()) + ": " + jsonString(entry.getValue().name()))
                .collect(Collectors.joining(",\n", "{\n", "\n}\n"));
    }

    private static void writeFile(Path path, String content) {
        try {
            Files.writeString(path, content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot write " + path, e);
        }
    }

    private static String jsonList(List<String> values) {
        return values.stream().map(DatasetGenerator::jsonString).collect(Collectors.joining(", ", "[", "]"));
    }

    private LocalDate randomDate() {
        long days = ChronoUnit.DAYS.between(firstDay, lastDay) + 1;
        return firstDay.plusDays(random.nextInt((int) days));
    }

    private LocalDate clampToPeriod(LocalDate date) {
        if (date.isBefore(firstDay)) {
            return firstDay;
        }
        return date.isAfter(lastDay) ? lastDay : date;
    }

    private Shop pickShop() {
        int ticket = random.nextInt(TOTAL_SHOP_WEIGHT);
        return SHOPS.stream()
                .filter(shop -> ticket < SHOPS.subList(0, SHOPS.indexOf(shop) + 1).stream()
                        .mapToInt(Shop::weight).sum())
                .findFirst()
                .orElseThrow();
    }

    private String pickIban() {
        return random.nextInt(100) < 55 ? ibans.get(0) : ibans.get(1);
    }

    private String pick(List<String> options) {
        return options.get(random.nextInt(options.size()));
    }

    private String newReference() {
        return "%s%06d".formatted(format.referencePrefix, nextReferenceNumber++);
    }

    private String newIban() {
        String accountPart = IntStream.range(0, 13)
                .mapToObj(index -> Integer.toString(random.nextInt(10)))
                .collect(Collectors.joining());
        return Iban.fromBban(BANK_CODE + accountPart).value();
    }
}
