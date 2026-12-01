(ns max-substring-combinator
  (:refer-clojure :exclude [max]))

(defn get-lines [filename]
  (try
    (with-open [reader (clojure.java.io/reader filename)]
      (let [lines (vec (line-seq reader))]
        lines))
    (catch java.io.FileNotFoundException e
      (println (str "Error: File not found at " filename))
      nil)
    (catch Exception e
      (println (str "An unexpected error occurred: " (.getMessage e)))
      nil)))

(defn- max-of-two-strings [s1 s2]
  "Compares two number strings and returns the lexicographically larger one."
  (cond
    (empty? s1) s2
    (empty? s2) s1
    :else
    ;; If both are non-empty, perform the BigInteger comparison
    (if (clojure.core/> (biginteger s1) (biginteger s2))
      s1
      s2)))

(defn find-max-concatenated-number [s max-k]
  "Finds the largest number (as a BigInt) formed by selecting a subsequence of up to max-k digits
  using an iterative Right-to-Left Dynamic Programming approach.

  The memoization table (dp-memo) stores:
  {index i => [max-subsequence-len-0, max-subsequence-len-1, ..., max-subsequence-len-max-k]}"

  (let [n (count s)
        actual-max-k (min max-k n)
        dp-memo (atom {n (vec (repeat (inc actual-max-k) ""))})
        indices (range (dec n) -1 -1)]

    (loop [remaining-indices indices]
      (when-let [i (first remaining-indices)]

        (let [current-digit-str (str (nth s i))
              right-memo (get @dp-memo (inc i))
              new-results (transient [""])] ; Stores results for index i. Initial result for k=0 is ""

          (loop [k 1]
            (if (<= k actual-max-k)
              (let [
                    subseq-without (nth right-memo k)
                    subseq-with (str current-digit-str (nth right-memo (dec k)))
                    max-subseq (max-of-two-strings subseq-with subseq-without)
                    ]
                (conj! new-results max-subseq)
                (recur (inc k)))
              (swap! dp-memo assoc i (persistent! new-results))))
          (recur (rest remaining-indices)))))
    (let [final-subsequences (get @dp-memo 0)
          final-numbers (map biginteger (filter #(not (empty? %)) final-subsequences))]

      (if (empty? final-numbers)
        (biginteger 0)
        (apply clojure.core/max final-numbers)))))

;; --- Examples ---
;(println "--- Example 1 (User Case: Max 3 digits \"91909\") ---")
;(println (find-max-concatenated-number "91909" 3))
;
;(println "--- Example 2 (Long String, small max-k (5) \"123987123987\") ---")
;(println (find-max-concatenated-number "123987123987" 5))
;
;(println "--- Example 3 (Sequential Digits, max-k=3) \"102030\" ---")
;(println (find-max-concatenated-number "102030" 3))
;
;(println "--- Example 4 (Large Max-K (10) \"543219876\") ---")
;(println (find-max-concatenated-number "543219876" 10))

(defn find-max-concatenated-number-2 [s]
  "Finds the largest number (as a BigInt) using 12 digits"
  (find-max-concatenated-number s 2))

(defn find-max-concatenated-number-12 [s]
  "Finds the largest number (as a BigInt) using 12 digits"
  (find-max-concatenated-number s 12))

(let [args *command-line-args*]
  (if (= 1 (count args))
    (let [lines (get-lines (first args))]
      (let [total (reduce + (map find-max-concatenated-number-2 lines))]
        (println (str "Total for 2: " total))
        )
      (let [total (reduce + (map find-max-concatenated-number-12 lines))]
        (println (str "Total for 12: " total))
        )
      )
    (println "Usage: clojure -M <script-name.clj> <input-file>")))
