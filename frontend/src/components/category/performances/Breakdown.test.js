import "@testing-library/jest-dom";
import React from "react";
import { render, screen } from "@testing-library/react";
import Breakdown from "./Breakdown";
import { ThemeContext } from "../../../context/theme/ThemeContext";

const renderBreakdown = (performance) =>
   render(
      <ThemeContext.Provider value={{ theme: "light" }}>
         <Breakdown performance={{ transactionCount: 1, ...performance }} />
      </ThemeContext.Provider>
   );

describe("Breakdown status", () => {
   test.each([
      ["$0", 0],
      ["negative", -50],
   ])("says there is no budget when it is %s, even with spending", (_, totalAmountAllocated) => {
      renderBreakdown({ totalSpend: 75, totalAmountAllocated, categoryPercentUtilization: 0 });

      expect(screen.getByText("No Budget")).toBeInTheDocument();
      expect(screen.queryByText("On Track")).not.toBeInTheDocument();
      expect(screen.getByText("0.0%")).toBeInTheDocument();
      expect(screen.getByText("$75.00")).toBeInTheDocument();
   });

   test("still says On Track up to and including the full budget", () => {
      renderBreakdown({ totalSpend: 100, totalAmountAllocated: 100, categoryPercentUtilization: 1 });

      expect(screen.getByText("On Track")).toBeInTheDocument();
   });

   test("still says Over Budget above the budget", () => {
      renderBreakdown({ totalSpend: 150, totalAmountAllocated: 100, categoryPercentUtilization: 1.5 });

      expect(screen.getByText("Over Budget")).toBeInTheDocument();
   });
});
