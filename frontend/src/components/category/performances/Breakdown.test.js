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

describe("Breakdown status pill", () => {
   test("within a budget above $0 is On Track", () => {
      renderBreakdown({ totalAmountAllocated: 100, totalSpend: 50, categoryPercentUtilization: 0.5 });
      expect(screen.getByText("On Track")).toBeInTheDocument();
   });

   test("overspent on a budget above $0 is Over Budget", () => {
      renderBreakdown({ totalAmountAllocated: 100, totalSpend: 120, categoryPercentUtilization: 1.2 });
      expect(screen.getByText("Over Budget")).toBeInTheDocument();
      expect(screen.queryByText("On Track")).not.toBeInTheDocument();
   });

   test("$120 spent against a $0 budget is Over Budget", () => {
      renderBreakdown({ totalAmountAllocated: 0, totalSpend: 120, categoryPercentUtilization: 0 });
      expect(screen.getByText("$-120.00")).toBeInTheDocument();
      expect(screen.getByText("Over Budget")).toBeInTheDocument();
      expect(screen.queryByText("On Track")).not.toBeInTheDocument();
   });
});
