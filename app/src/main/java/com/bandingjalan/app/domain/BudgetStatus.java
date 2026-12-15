package com.bandingjalan.app.domain;

import java.util.Objects;

public final class BudgetStatus {
    public final boolean isWithinBudget;
    /** >0 = remaining when within; >0 = overspend when over. */
    public final long diff;
    /** total/budget capped at 1.0 for the ratio bar. */
    public final float ratio;

    public BudgetStatus(boolean isWithinBudget, long diff, float ratio) {
        this.isWithinBudget = isWithinBudget;
        this.diff = diff;
        this.ratio = ratio;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BudgetStatus)) return false;
        BudgetStatus that = (BudgetStatus) o;
        return isWithinBudget == that.isWithinBudget
                && diff == that.diff
                && Float.compare(that.ratio, ratio) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(isWithinBudget, diff, ratio);
    }
}
