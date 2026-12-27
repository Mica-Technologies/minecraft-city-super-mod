package com.micatechnologies.minecraft.csm.signage;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class IdleBudgetTest {

  @Test
  void theLeastRecentlyUsedGoesOnceItIsIdle() {
    IdleBudget<String> budget = new IdleBudget<>(10, Long.MAX_VALUE, 1000);
    budget.use("a", 6, 0);
    budget.use("b", 6, 100);
    assertNull(budget.next(500));
    budget.touch("a", 900);
    assertNull(budget.next(1000));
    assertEquals("b", budget.next(1100));
    assertEquals(6, budget.total());
    assertNull(budget.next(10_000), "under the budget, nothing goes however idle it is");
  }

  @Test
  void whatIsInUseEveryFrameStaysPastTheBudgetButNotPastTheHardLimit() {
    IdleBudget<Integer> budget = new IdleBudget<>(2, 4, 1000);
    for (int i = 0; i < 4; i++) {
      budget.use(i, 1, i);
      assertNull(budget.next(i));
    }
    budget.use(4, 1, 4);
    assertEquals(Integer.valueOf(0), budget.next(4));
    assertNull(budget.next(4));
  }

  @Test
  void aSizeIsReplacedNotAddedAndRemovedThingsDoNotCount() {
    IdleBudget<String> budget = new IdleBudget<>(1, 1, 0);
    budget.use("a", 5, 0);
    budget.use("a", 3, 1);
    assertEquals(3, budget.total());
    budget.remove("a");
    budget.remove("a");
    assertEquals(0, budget.total());
    assertNull(budget.next(5));
  }
}
