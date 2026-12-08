import javax.swing.*;
import java.awt.*;

/**
 * BMI and Diet Planner (Java Swing)
 * Compile: javac BmiDietPlanner.java
 * Run:     java BmiDietPlanner
 */
public class BmiDietPlanner extends JFrame {

    private static final double[] ACTIVITY = {1.2, 1.375, 1.55, 1.725};
    private static final Color BLUE = new Color(74, 143, 199);
    private static final Color GREEN = new Color(31, 122, 92);
    private static final Color AMBER = new Color(212, 154, 31);
    private static final Color RED = new Color(196, 85, 59);

    private final JTextField ageField = new JTextField();
    private final JTextField weightField = new JTextField();
    private final JTextField heightField = new JTextField();
    private final JComboBox<String> unitBox = new JComboBox<>(new String[]{"Metric (kg, cm)", "Imperial (lb, inches)"});
    private final JComboBox<String> sexBox = new JComboBox<>(new String[]{"Male", "Female"});
    private final JComboBox<String> activityBox = new JComboBox<>(new String[]{
            "Mostly sitting", "Light exercise 1-3 days/week",
            "Moderate exercise 3-5 days/week", "Hard exercise 6-7 days/week"});
    private final JComboBox<String> goalBox = new JComboBox<>(new String[]{
            "Suggest for me", "Lose weight", "Maintain weight", "Gain weight"});
    private final JComboBox<String> dietBox = new JComboBox<>(new String[]{"Vegetarian", "Non-vegetarian"});
    private final JLabel weightLabel = new JLabel("Weight (kg)");
    private final JLabel heightLabel = new JLabel("Height (cm)");
    private final JLabel bmiLabel = new JLabel("BMI: --");
    private final Gauge gauge = new Gauge();
    private final JTextArea output = new JTextArea();

    public BmiDietPlanner() {
        super("BMI and Diet Planner");
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JPanel form = new JPanel(new GridLayout(0, 2, 8, 10));
        form.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 8));
        form.add(new JLabel("Units")); form.add(unitBox);
        form.add(new JLabel("Age")); form.add(ageField);
        form.add(new JLabel("Sex")); form.add(sexBox);
        form.add(weightLabel); form.add(weightField);
        form.add(heightLabel); form.add(heightField);
        form.add(new JLabel("Activity")); form.add(activityBox);
        form.add(new JLabel("Goal")); form.add(goalBox);
        form.add(new JLabel("Diet")); form.add(dietBox);

        JButton calcButton = new JButton("Calculate and get plan");
        calcButton.addActionListener(e -> calculate());
        form.add(new JLabel()); form.add(calcButton);

        unitBox.addActionListener(e -> {
            boolean imperial = unitBox.getSelectedIndex() == 1;
            weightLabel.setText(imperial ? "Weight (lb)" : "Weight (kg)");
            heightLabel.setText(imperial ? "Height (inches)" : "Height (cm)");
        });

        bmiLabel.setFont(bmiLabel.getFont().deriveFont(Font.BOLD, 30f));
        output.setEditable(false);
        output.setLineWrap(true);
        output.setWrapStyleWord(true);
        output.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        output.setText("Enter your details and press the button to see your results.");

        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.add(bmiLabel, BorderLayout.NORTH);
        top.add(gauge, BorderLayout.CENTER);
        gauge.setPreferredSize(new Dimension(300, 44));

        JPanel right = new JPanel(new BorderLayout(0, 10));
        right.setBorder(BorderFactory.createEmptyBorder(16, 8, 16, 16));
        right.add(top, BorderLayout.NORTH);
        right.add(new JScrollPane(output), BorderLayout.CENTER);

        JPanel root = new JPanel(new BorderLayout());
        root.add(form, BorderLayout.WEST);
        root.add(right, BorderLayout.CENTER);
        setContentPane(root);
        setSize(860, 560);
        setLocationRelativeTo(null);
    }

    private void calculate() {
        double age, w, h;
        try {
            age = Double.parseDouble(ageField.getText().trim());
            w = Double.parseDouble(weightField.getText().trim());
            h = Double.parseDouble(heightField.getText().trim());
        } catch (NumberFormatException ex) {
            error("Please enter numbers in age, weight and height.");
            return;
        }
        if (unitBox.getSelectedIndex() == 1) {
            w *= 0.45359237;
            h *= 2.54;
        }
        if (age < 15 || age > 100) { error("Enter an age between 15 and 100."); return; }
        if (w < 20 || w > 400) { error("Enter a realistic weight."); return; }
        if (h < 100 || h > 250) { error("Enter a height between 100 and 250 cm (39 to 98 inches)."); return; }

        double m = h / 100.0;
        double bmi = w / (m * m);
        String category = bmi < 18.5 ? "Underweight" : bmi < 25 ? "Healthy weight" : bmi < 30 ? "Overweight" : "Obese";

        int goal = goalBox.getSelectedIndex(); // 0 auto, 1 lose, 2 maintain, 3 gain
        if (goal == 0) goal = bmi < 18.5 ? 3 : bmi < 25 ? 2 : 1;
        boolean male = sexBox.getSelectedIndex() == 0;

        // Mifflin-St Jeor equation
        double bmr = 10 * w + 6.25 * h - 5 * age + (male ? 5 : -161);
        double tdee = bmr * ACTIVITY[activityBox.getSelectedIndex()];
        double target = goal == 1 ? tdee - 500 : goal == 3 ? tdee + 400 : tdee;
        target = Math.max(target, male ? 1500 : 1200);
        long calories = Math.round(target / 10.0) * 10;
        long protein = Math.round(w * (goal == 1 ? 1.6 : goal == 3 ? 1.8 : 1.2));

        double lo = 18.5 * m * m, hi = 24.9 * m * m;
        String diff = bmi < 18.5 ? String.format("Gain about %.1f kg to reach the healthy range.", lo - w)
                : bmi >= 25 ? String.format("Lose about %.1f kg to reach the healthy range.", w - hi)
                : "You are within the healthy range.";

        String[] goalNames = {"", "Weight loss", "Weight maintenance", "Weight gain"};
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("Category: %s%n", category));
        sb.append(String.format("Healthy weight for your height: %.1f - %.1f kg%n", lo, hi));
        sb.append(diff).append("\n\n");
        sb.append(String.format("Daily target for %s: %d kcal%n", goalNames[goal].toLowerCase(), calories));
        sb.append(String.format("Protein per day: %d g%n%n", protein));
        sb.append(goalNames[goal]).append(" plan: one sample day\n");
        boolean veg = dietBox.getSelectedIndex() == 0;
        for (String meal : meals(goal, veg)) sb.append("  - ").append(meal).append("\n");
        sb.append("\nTips\n");
        for (String tip : tips(goal)) sb.append("  - ").append(tip).append("\n");
        sb.append("\nThis is general guidance only, not medical advice. BMI does not measure body fat or muscle. "
                + "If you are pregnant, under 18 or have a medical condition, check with a doctor or dietitian.");

        bmiLabel.setText(String.format("BMI: %.1f  (%s)", bmi, category));
        gauge.setBmi(bmi);
        output.setText(sb.toString());
        output.setCaretPosition(0);
    }

    private void error(String message) {
        JOptionPane.showMessageDialog(this, message, "Check your input", JOptionPane.WARNING_MESSAGE);
    }

    private static String[] meals(int goal, boolean veg) {
        if (goal == 1) {
            return veg ? new String[]{
                    "Breakfast: Vegetable poha or 2 besan chillas with mint chutney, tea without sugar",
                    "Lunch: 2 rotis, a bowl of dal, a large plate of salad and a small bowl of sabzi",
                    "Snack: Roasted chana or a fruit with a glass of buttermilk",
                    "Dinner: Paneer or tofu bhurji with sauteed vegetables and 1 roti, or moong dal soup"}
                    : new String[]{
                    "Breakfast: 2 egg omelette with vegetables and 1 slice of whole wheat toast",
                    "Lunch: Grilled chicken or fish, a bowl of dal, salad and 1 roti or a small portion of rice",
                    "Snack: A boiled egg or roasted chana with green tea",
                    "Dinner: Chicken or egg curry (light on oil) with sauteed vegetables and 1 roti"};
        }
        if (goal == 3) {
            return veg ? new String[]{
                    "Breakfast: 2 stuffed parathas with butter and curd, a banana milkshake with nuts",
                    "Lunch: A big bowl of rice, 2 rotis, dal with ghee, paneer sabzi and curd",
                    "Snack: Peanut butter sandwich or dry fruits with a glass of full-fat milk",
                    "Dinner: Rajma or chole with rice, 2 rotis and a bowl of kheer or a fruit"}
                    : new String[]{
                    "Breakfast: 3 egg omelette with 2 toasts and butter, plus a banana shake",
                    "Lunch: A big bowl of rice, 2 rotis, dal, chicken or fish curry and curd",
                    "Snack: Peanut butter sandwich or nuts with a glass of full-fat milk",
                    "Dinner: Chicken or egg curry with rice, 2 rotis and a fruit"};
        }
        return veg ? new String[]{
                "Breakfast: Vegetable upma or 2 parathas with curd and a fruit",
                "Lunch: 2-3 rotis or a cup of rice, dal, sabzi, salad and curd",
                "Snack: Handful of nuts and a fruit, or sprouts chaat",
                "Dinner: Paneer or rajma with 2 rotis, vegetables and a salad"}
                : new String[]{
                "Breakfast: 2 eggs, whole wheat toast and a fruit",
                "Lunch: Rice or 2-3 rotis, dal, chicken or fish curry, salad and curd",
                "Snack: Handful of nuts and a fruit, or a glass of milk",
                "Dinner: Chicken or egg curry with 2 rotis, vegetables and a salad"};
    }

    private static String[] tips(int goal) {
        if (goal == 1) return new String[]{
                "Aim for a steady loss of 0.25-0.5 kg per week.",
                "Fill half your plate with vegetables; keep sugary drinks and fried snacks occasional.",
                "Drink water before meals and walk 30 minutes a day."};
        if (goal == 3) return new String[]{
                "Aim for a gain of 0.25-0.5 kg per week; eat 5-6 times a day if big meals feel heavy.",
                "Add calorie-dense foods such as nuts, ghee, milk, banana and peanut butter.",
                "Do strength training 3 days a week so extra calories build muscle."};
        return new String[]{
                "Keep your weight in the healthy range by matching what you eat to how active you are.",
                "Include protein at every meal and vary your vegetables through the week.",
                "Weigh yourself once a week at the same time of day."};
    }

    /** Colour bar from BMI 15 to 40 with a marker at the user's BMI. */
    private static class Gauge extends JPanel {
        private double bmi = -1;

        void setBmi(double bmi) { this.bmi = bmi; repaint(); }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), barY = 14, barH = 14;
            double min = 15, max = 40;
            double[] edges = {15, 18.5, 25, 30, 40};
            Color[] colors = {BLUE, GREEN, AMBER, RED};
            for (int i = 0; i < colors.length; i++) {
                int x1 = (int) ((edges[i] - min) / (max - min) * w);
                int x2 = (int) ((edges[i + 1] - min) / (max - min) * w);
                g2.setColor(colors[i]);
                g2.fillRect(x1, barY, x2 - x1, barH);
            }
            g2.setColor(getForeground());
            g2.setFont(g2.getFont().deriveFont(11f));
            for (double e : edges) {
                int x = (int) ((e - min) / (max - min) * (w - 1));
                String s = (e == 18.5) ? "18.5" : String.valueOf((int) e);
                int sw = g2.getFontMetrics().stringWidth(s);
                g2.drawString(s, Math.max(0, Math.min(w - sw, x - sw / 2)), barY + barH + 14);
            }
            if (bmi > 0) {
                double clamped = Math.max(min, Math.min(max, bmi));
                int x = (int) ((clamped - min) / (max - min) * (w - 1));
                g2.setStroke(new BasicStroke(3f));
                g2.drawLine(x, barY - 8, x, barY + barH + 4);
            }
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new BmiDietPlanner().setVisible(true));
    }
}
