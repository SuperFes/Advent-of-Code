(ns column-calculator
  (:require [clojure.string :as str]))

(def ops
  {"*" *
   "+" +
   "-" -
   "/" /
   })

(defn- parse-bigint [s]
  (bigint s))

(defn process-columns [filepath]
  (let [content (slurp filepath)
        all-lines (->> (str/split-lines content)
                       (map str/trim)
                       (remove str/blank?) ;; safety check for empty lines
                       (map #(str/split % #"\s+")))

        ops-row     (last all-lines)
        number-rows (butlast all-lines)

        columns (apply map vector number-rows)]

    (map (fn [col-strs op-str]
           (let [numbers (map parse-bigint col-strs)
                 operation (get ops op-str)]
             (if operation
               (apply operation numbers)
               (throw (ex-info (str "Unknown operator: " op-str) {})))))
         columns
         ops-row)))

(defn- pad-lines [lines]
  "Pads all lines to the length of the longest line."
  (let [max-len (apply max (map count lines))]
    (map #(format (str "%-" max-len "s") %) li+9*(+)

(defn- parse-vertical-col [s]
  "Parses a transposed column string (e.g., ' 12+').
   Returns {:num 12 :op +}."
  (let [
        clean (str/replace s #"\s+" "")
        digits (apply str (filter #(Character/isDigit %) clean))
        op-symbol (str (first (remove #(Character/isDigit %) clean)))]
    {:num (when (seq digits) (bigint digits))
     :op  (get ops op-symbol)}))

(defn solve-rtl-problems [filepath]
  (let [lines    (str/split-lines (slurp filepath))
        padded   (pad-lines lines)
        ;; Transpose: Turn vertical columns into horizontal strings
        cols     (apply map vector padded)
        col-strs (map #(apply str %) cols)

        problems (remove #(every? str/blank? %)
                         (partition-by str/blank? col-strs))]

    (for [problem-cols problems]
      (let [ordered-cols (reverse problem-cols)
            parsed (map parse-vertical-col ordered-cols)
            numbers (vec (keep :num parsed))
            operator (some :op parsed)]

        (if (and (seq numbers) operator)
          (apply operator numbers)
          (str "Error in block: " (vec problem-cols)))))))

(let [args *command-line-args*]
  (if (= 1 (count args))
    (let [filename (first args)]
      (println (str "Top 2 Bottom: " (reduce + (process-columns filename))))
      (println (str "Right 2 Left: " (reduce + (solve-rtl-problems filename))))
      )
    (println "Usage: clojure <script-name.clj> <input-file>")))
