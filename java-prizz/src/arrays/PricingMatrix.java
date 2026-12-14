package arrays;

public class PricingMatrix {

    private final double[][] rateMultipliers;

    public PricingMatrix() {
        this.rateMultipliers = new double[][] {
            { 1.00, 1.15, 1.30 },
            { 1.25, 1.40, 1.65 },
            { 1.75, 1.95, 2.25 }
        };
    }

    public double calculateAdjustedBudget(double baseBudget, int urgencyTier, int zoneIndex) {
        if (!Double.isFinite(baseBudget) || baseBudget < 0) {
            throw new IllegalArgumentException("Base budget must be non-negative.");
        }
        if (urgencyTier < 0 || urgencyTier >= rateMultipliers.length) {
            throw new IllegalArgumentException("Invalid urgency tier: " + urgencyTier);
        }
        if (zoneIndex < 0 || zoneIndex >= rateMultipliers[0].length) {
            throw new IllegalArgumentException("Invalid zone index: " + zoneIndex);
        }
        return baseBudget * rateMultipliers[urgencyTier][zoneIndex];
    }

    public void displayMatrix() {
        System.out.println("\nRate Multipliers (Tier vs Zone):");
        System.out.println("Tier / Zone        Metro       Suburban      Remote");
        String[] tierLabels = { "0 Standard ", "1 Urgent   ", "2 Emergency" };
        for (int r = 0; r < rateMultipliers.length; r++) {
            System.out.printf("%s:   ", tierLabels[r]);
            for (int c = 0; c < rateMultipliers[r].length; c++) {
                System.out.printf("  %6.2fx    ", rateMultipliers[r][c]);
            }
            System.out.println();
        }
    }
}

