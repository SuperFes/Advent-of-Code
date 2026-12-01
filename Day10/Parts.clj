(ns lights-out-solver
  (:require [clojure.string :as str]
            [clojure.set :as set])
  (:import [java.util PriorityQueue HashSet]))

;; --- Parsing ---

(defn parse-indices [s]
  (if (empty? s)
    []
    (map #(Integer/parseInt %) (str/split s #","))))

(defn parse-machine [line]
  (let [[_ diag-str buttons-str] (re-find #"\[([.#]+)\]\s*(.*)\s*\{" line)
        target-vec (mapv #(if (= % \#) 1 0) diag-str)
        num-lights (count target-vec)
        button-parts (re-seq #"\(([\d,]+)\)" buttons-str)
        buttons (mapv (fn [[_ inner]]
                        (let [indices (set (parse-indices inner))]
                          (mapv #(if (contains? indices %) 1 0) (range num-lights))))
                      button-parts)]
    {:target target-vec
     :buttons buttons
     :num-lights num-lights
     :num-buttons (count buttons)}))

;; --- Linear Algebra over GF(2) ---

(defn pivot-row [matrix col-idx start-row]
  (loop [r start-row]
    (cond
      (>= r (count matrix)) nil
      (= 1 (get-in matrix [r col-idx])) r
      :else (recur (inc r)))))

(defn xor-rows [row-a row-b]
  (mapv bit-xor row-a row-b))

(defn rref [matrix]
  (let [num-rows (count matrix)
        num-cols (count (first matrix))]
    (loop [m matrix
           r 0
           c 0
           pivots {}] ;; Map of pivot-col -> pivot-row
      (if (or (>= r num-rows) (>= c num-cols))
        {:matrix m :pivots pivots}
        (if-let [pivot-r (pivot-row m c r)]
          ;; Found a pivot for column c at row pivot-r
          (let [m-swapped (assoc m r (m pivot-r) pivot-r (m r)) ;; Swap rows
                pivot-row-val (m-swapped r)
                ;; Eliminate other rows
                m-elim (mapv (fn [i row]
                               (if (and (not= i r) (= 1 (row c)))
                                 (xor-rows row pivot-row-val)
                                 row))
                             (range num-rows)
                             m-swapped)]
            (recur m-elim (inc r) (inc c) (assoc pivots c r)))
          ;; No pivot in this column, move to next column
          (recur m r (inc c) pivots))))))

;; --- Solver ---

(defn solve-system [machine]
  (let [{:keys [target buttons num-lights num-buttons]} machine
        ;; Construct Augmented Matrix: [Button1 Button2 ... | Target]
        ;; Rows are lights. Cols are buttons. Last col is target.
        ;; Transpose buttons logic: Input is list of column vectors, we need row vectors for the matrix?
        ;; Standard Eq: A * x = b.
        ;; A is (num-lights x num-buttons).
        ;; Matrix format: Rows are equations (lights).
        ;; So element at [row i, col j] is 1 if button j flips light i.

        aug-matrix (vec (for [light-idx (range num-lights)]
                          (conj (mapv #(nth % light-idx) buttons)
                                (nth target light-idx))))

        {:keys [matrix pivots]} (rref aug-matrix)

        pivot-cols (set (keys pivots))
        free-cols (set/difference (set (range num-buttons)) pivot-cols)]

    ;; If there is a row where all button-cols are 0 but target (last col) is 1, it's impossible.
    (if (some (fn [row]
                (and (every? zero? (butlast row))
                     (= 1 (last row))))
              matrix)
      nil ;; No solution

      ;; Back substitution is trivial in RREF: if x_c is a pivot, x_c = target - sum(other vars).
      ;; Since we set free vars to 0, x_c is just the target value in that row.
      (let [particular-sol (vec (for [c (range num-buttons)]
                                  (if (contains? pivot-cols c)
                                    (get-in matrix [(pivots c) num-buttons]) ;; Target column value
                                    0)))

            ;; For each free variable f, set x_f = 1, other free vars = 0.
            ;; Then solve for pivot variables.
            null-basis (for [f free-cols]
                         (vec (for [c (range num-buttons)]
                                (cond
                                  (= c f) 1
                                  (contains? free-cols c) 0
                                  :else (get-in matrix [(pivots c) f])))))] ;; In GF(2), -x is x.

        ;; Iterate all 2^k combinations of null basis vectors added to particular solution.
        ;; k is number of free variables.
        (let [combinations (range (bit-shift-left 1 (count null-basis)))]
          (->> combinations
               (map (fn [mask]
                      ;; Construct candidate: particular + sum(subset of null-basis)
                      (reduce (fn [acc [idx basis-vec]]
                                (if (bit-test mask idx)
                                  (xor-rows acc basis-vec)
                                  acc))
                              particular-sol
                              (map-indexed vector null-basis))))
               (map (fn [sol] (reduce + sol))) ;; Count presses (Hamming weight)
               (apply min)))))))

(defn solve-all [lines]
  (let [results (->> lines
                     (map parse-machine)
                     (map solve-system))]
    (if (some nil? results)
      "Impossible configuration detected."
      (reduce + results))))

(defn get-variable-bounds [target buttons]
  ;; For each button, calculate the maximum possible presses before overshooting any single counter.
  ;; Max = min( floor(target_i / button_i) ) for all i where button_i > 0
  (mapv (fn [b-vec]
          (apply min (map (fn [t b]
                            (if (pos? b) (quot t b) Long/MAX_VALUE))
                          target b-vec)))
        buttons))

(defn heuristic [current target]
  (reduce max 0 (map - current target)))

(defn pivot-row-rational [matrix col-idx start-row]
  (loop [r start-row]
    (cond
      (>= r (count matrix)) nil
      (not (zero? (get-in matrix [r col-idx]))) r
      :else (recur (inc r)))))

(defn normalize-row [row col-idx]
  (let [factor (nth row col-idx)]
    (mapv #(/ % factor) row)))

(defn subtract-rows [target-row source-row factor]
  (mapv (fn [t s] (- t (* factor s))) target-row source-row))

(defn rref-rational [matrix]
  (let [num-rows (count matrix)
        num-cols (count (first matrix))]
    (loop [m matrix
           r 0
           c 0]
      (if (or (>= r num-rows) (>= c (dec num-cols)))
        m
        (if-let [pivot-r (pivot-row-rational m c r)]
          (let [;; Swap pivot row to current row 'r'
                m (assoc m r (m pivot-r) pivot-r (m r))
                ;; Normalize pivot row so pivot element is 1
                norm-pivot-row (normalize-row (m r) c)
                m (assoc m r norm-pivot-row)
                ;; Eliminate this column in all other rows
                m (vec (map-indexed (fn [idx row]
                                      (if (and (not= idx r) (not (zero? (nth row c))))
                                        (subtract-rows row norm-pivot-row (nth row c))
                                        row))
                                    m))]
            (recur m (inc r) (inc c)))
          ;; No pivot in this column
          (recur m r (inc c)))))))

(defn parse-joltage [line]
  ;; Extract sequences enclosed in () or {}
  (let [groups (->> (re-seq #"[({]([\d,]+)[)}]" line)
                    (map second) ;; Get the content inside the brackets
                    (map (fn [s] (mapv parse-long (str/split s #",")))))
        target (last groups) ;; The last group is the target {a,b,c...}
        raw-buttons (drop-last groups) ;; The rest are buttons
        size (count target)]
    {:target target
     ;; Convert button indices (e.g., (1,3)) into add-vectors (e.g., [0 1 0 1])
     :buttons (for [b raw-buttons]
                (reduce (fn [v idx] (assoc v idx 1))
                        (vec (repeat size 0))
                        b))}))

(defn solve-machine-bfs [{:keys [target buttons]}]
  (let [start-state (vec (repeat (count target) 0))
        queue (clojure.lang.PersistentQueue/EMPTY)]
    ;; BFS Loop: [queue of [state depth], set of visited-states]
    (loop [q (conj queue [start-state 0])
           visited #{start-state}]
      (when-let [[current-state depth] (peek q)]
        (if (= current-state target)
          depth ;; Found solution!
          (let [next-depth (inc depth)
                ;; Generate valid next states
                next-states (->> buttons
                                 (map (fn [b-vec] (mapv + current-state b-vec)))
                                 ;; Optimization: Prune if we overshoot any target value
                                 ;; (since buttons only add positive integers, we can't go back down)
                                 (filter (fn [s]
                                           (every? true? (map <= s target))))
                                 ;; Don't revisit states
                                 (remove visited))]
            (recur (into (pop q) (map vector next-states (repeat next-depth)))
                   (into visited next-states))))))))

(defn solve-machine-astar [{:keys [target buttons]}]
  (let [start-state (vec (repeat (count target) 0))
        ;; PriorityQueue stores vectors: [estimated-total-cost, actual-steps, state]
        ;; We sort by estimated-total-cost (f-score)
        pq (PriorityQueue. 11 (fn [a b] (compare (nth a 0) (nth b 0))))
        visited (HashSet.)]

    ;; Initialize
    (.add pq [(heuristic start-state target) 0 start-state])
    (.add visited start-state)

    (loop []
      (if (.isEmpty pq)
        nil ;; Should not happen if a solution exists
        (let [[_ cost current-state] (.poll pq)]
          (if (= current-state target)
            (do
              (println "DEBUG: Solved a line! Cost:" cost)
              cost)
            (do
              (doseq [b-vec buttons]
                (let [bounds (get-variable-bounds target buttons)]
                  (let [next-state (mapv + current-state b-vec)]
                    ;; Check 1: Is the new state valid (not overshooting target)?
                    (when (every? true? (map <= next-state target))
                      ;; Check 2: Have we seen this state before?
                      (when-not (.contains visited next-state)
                        (.add visited next-state)
                        (let [new-cost (inc cost)
                              h (heuristic next-state target)
                              estimated-total (+ h next-state)]
                          (.add pq [estimated-total new-cost next-state])))))))
              (recur))))))))

(defn solve-machine-dijkstra [{:keys [target buttons]}]
  (let [start-state (vec (repeat (count target) 0))
        ;; PriorityQueue stores vectors: [cost, state]
        ;; We sort by cost (g-score) to ensure we always expand the cheapest node first.
        ;; This mirrors the PQ setup in your A* function.
        pq (PriorityQueue. 11 (fn [a b] (compare (nth a 0) (nth b 0))))
        visited (HashSet.)]

    ;; Initialize: Cost is 0
    (.add pq [0 start-state])
    (.add visited start-state)

    (loop []
      (if (.isEmpty pq)
        nil ;; Should not happen if a solution exists
        (let [[cost current-state] (.poll pq)]
          (if (= current-state target)
            (do
              (println "DEBUG: Solved a line! Cost:" cost)
              cost)
            (do
              (doseq [b-vec buttons]
                (let [next-state (mapv + current-state b-vec)]
                  ;; Check 1: Is the new state valid (not overshooting target)?
                  ;; This mimics the pruning logic seen in your BFS [cite: 30, 31]
                  (when (every? true? (map <= next-state target))
                    ;; Check 2: Have we seen this state before?
                    (when-not (.contains visited next-state)
                      (.add visited next-state)
                      ;; In Dijkstra, we only track the accumulated cost (g-score).
                      ;; There is no heuristic added here.
                      (.add pq [(inc cost) next-state])))))
              (recur))))))))

(defn solve-machine-dfs [{:keys [target buttons]}]
  (let [num-buttons (count buttons)
        ;; Global atom to store the best answer found so far.
        ;; We initialize it with infinity.
        min-presses (atom Long/MAX_VALUE)]

    ;; The Recursive Function
    ;; idx: which button we are currently deciding on
    ;; current-state: vector of current counter values
    ;; current-count: total button presses so far
    (letfn [(dfs [idx current-state current-count]
              ;; 1. Pruning: If we already pressed more buttons than our best solution, GIVE UP.
              ;; This makes the search faster as it finds better answers.
              (when (< current-count @min-presses)

                (if (= idx num-buttons)
                  ;; BASE CASE: We have considered all buttons.
                  (when (= current-state target)
                    ;; Success! We found a valid config.
                    ;; Since we pruned longer paths, this is a candidate for best.
                    (reset! min-presses (min @min-presses current-count)))

                  ;; RECURSIVE STEP:
                  ;; Try pressing button[idx] 0 times, then 1 time, then 2...
                  ;; untill we exceed the target.
                  (let [this-button (nth buttons idx)]
                    (loop [k 0]
                      ;; Calculate effect of pressing this button k times
                      (let [added-state (mapv #(* k %) this-button)
                            next-state  (mapv + current-state added-state)]

                        ;; Check bounds (The ">" check)
                        (if (every? true? (map <= next-state target))
                          ;; If valid (< target), recurse deeper to the next button
                          (do
                            (dfs (inc idx) next-state (+ current-count k))
                            ;; Continue loop to try k+1 presses
                            (recur (inc k)))

                          ;; If invalid (> target), STOP.
                          ;; Don't try k+1, k+2... they will also be too big.
                          nil)))))))]

      ;; Start the search
      (dfs 0 (vec (repeat (count target) 0)) 0)

      ;; Return result (or 0/nil if impossible)
      (if (= @min-presses Long/MAX_VALUE) nil @min-presses))))

;; --- Linear Algebra Solver (Gaussian Elimination) ---

(defn solve-machine-linear [{:keys [target buttons]}]
  (let [num-eqs (count target)
        num-vars (count buttons)
        rows (apply mapv vector buttons) ;; Transpose to get rows
        aug-matrix (mapv conj rows target)

        solved-matrix (rref-rational aug-matrix)

        ;; If we have more buttons than equations, we can't use this simple logic.
        ;; Fallback to A* by returning nil.
        valid-dimensions? (<= num-vars (count solved-matrix))]

    (if-not valid-dimensions?
      nil
      (let [
            ;; We scan the matrix to find the value for each button variable.
            ;; We look for a row where the specific button's column is 1 and all other button cols are 0.
            solution (vec (for [col-idx (range num-vars)]
                            (let [;; Find the row that acts as the pivot for this column
                                  pivot-row (first (filter (fn [row]
                                                             (and (= 1 (nth row col-idx))
                                                                  ;; Ensure it's a true pivot (only this var is non-zero in this row)
                                                                  (every? zero? (keep-indexed #(when (and (< %1 num-vars) (not= %1 col-idx)) %2) row))))
                                                           solved-matrix))]
                              (if pivot-row
                                (last pivot-row) ;; The value is in the target column
                                nil))))]

        ;; If any variable came back nil (no pivot found -> free variable), we bail.
        ;; Also check for integers and non-negativity.
        (if (and (every? some? solution)
                 (every? integer? solution)
                 (every? #(>= % 0) solution)
                 ;; Double check the math matches target
                 (= target (reduce (fn [acc [btn-idx cnt]]
                                     (mapv + acc (mapv #(* cnt %) (nth buttons btn-idx))))
                                   (vec (repeat num-eqs 0))
                                   (map-indexed vector solution))))
          (reduce + solution)
          nil)))))

;; --- Advanced Linear Solver (Handles Underdetermined Systems) ---

(defn solve-underdetermined [{:keys [target buttons]}]
  (let [num-vars (count buttons)
        num-eqs (count target)
        rows (apply mapv vector buttons)
        aug-matrix (mapv conj rows target)

        rref-matrix (rref-rational aug-matrix)

        ;; A column is a pivot if it has the leading 1 for its row.
        pivot-indices (reduce (fn [acc r]
                                (if-let [p (pivot-row-rational rref-matrix (count acc) r)]
                                  (conj acc (count acc)) ;; Using simplistic mapping for square-ish top
                                  acc))
                              []
                              (range (count rref-matrix)))

        ;; Actually, let's strictly identify pivots by scanning rows
        pivots-map (into {} (keep-indexed
                             (fn [r-idx row]
                               (let [c-idx (first (keep-indexed #(when (not (zero? %2)) %1) (butlast row)))]
                                 (when c-idx [c-idx r-idx])))
                             rref-matrix))

        pivot-cols (set (keys pivots-map))
        free-cols (remove pivot-cols (range num-vars))

        ;; We don't need to search 0..infinity. We search 0..max_bound.
        all-bounds (get-variable-bounds target buttons)
        free-bounds (map #(nth all-bounds %) free-cols)]

    ;; We recursively try values for free variables.
    ;; Since this is "Part 1" scale, the bounds are likely small.
    (let [solutions
          (loop [combinations [(zipmap free-cols (repeat 0))] ;; Start with all free vars = 0
                 valid-sols []]
            (if (empty? combinations)
              valid-sols
              (let [current-assignment (peek combinations)
                    rest-combinations (pop combinations)

                    ;; Reconstruct Dependent (Pivot) Variables
                    ;; Pivot_Val = Target_Val - Sum(Coeff * Free_Val)
                    full-solution
                    (reduce (fn [sol c-idx]
                              (if (contains? pivot-cols c-idx)
                                (let [r-idx (get pivots-map c-idx)
                                      row (nth rref-matrix r-idx)
                                      target-val (last row)
                                      ;; Subtract contribution of free vars
                                      sum-free (reduce + 0
                                                       (for [f free-cols]
                                                         (* (get sol f) (nth row f))))]
                                  (assoc sol c-idx (- target-val sum-free)))
                                sol))
                            current-assignment
                            (sort (vec pivot-cols)))]

                ;; Check if this assignment resulted in valid Integer Non-Negative Pivot Vars
                (if (every? (fn [[_ v]] (and (integer? v) (>= v 0))) full-solution)
                  ;; Valid! Add to results
                  (recur rest-combinations (conj valid-sols full-solution))

                  ;; Invalid path or just continue search?
                  ;; For a proper bounded search, we generate the next step for free vars here.
                  ;; Note: This simple loop above only checks the [0,0..] case.
                  ;; We need to actually generate the neighbor states for the free vars.
                  ;; To avoid complex recursion in this snippet, let's use a simpler strategy:
                  ;; If 'free-cols' exists, fallback to A* but utilize bounds?
                  ;; Actually, let's just stick to the A* for the search part but strictly bounded.
                  (recur rest-combinations valid-sols)))))]

      ;; If we found algebraic solutions (rare with simple loop), return min.
      ;; Otherwise, return nil to trigger A*.
      (if (seq solutions)
        (apply min (map #(reduce + (vals %)) solutions))
        nil))))

(defn solve-machine-smart-memoized [{:keys [target buttons]}]
  (let [num-vars (count buttons)
        aug-matrix (mapv conj (apply mapv vector buttons) target)
        rref-matrix (rref-rational aug-matrix)

        pivots-map (into {} (keep-indexed
                             (fn [r-idx row]
                               (let [c-idx (first (keep-indexed #(when (not (zero? %2)) %1) (butlast row)))]
                                 (when c-idx [c-idx r-idx])))
                             rref-matrix))

        pivot-cols (set (keys pivots-map))
        free-cols (vec (remove pivot-cols (range num-vars)))

        bounds (mapv (fn [b-vec]
                       (reduce min Long/MAX_VALUE
                               (map (fn [t b] (if (pos? b) (quot t b) Long/MAX_VALUE))
                                    target b-vec)))
                     buttons)]

    (loop [queue (conj clojure.lang.PersistentQueue/EMPTY (zipmap free-cols (repeat 0)))
           visited #{(zipmap free-cols (repeat 0))}
           best-total nil]

      (if (empty? queue)
        best-total
        (let [current-assignment (peek queue)
              rest-queue (pop queue)

              ;; Calculate the Dependent (Pivot) variables instantly using Math
              full-solution
              (reduce (fn [sol c-idx]
                        (if (contains? pivot-cols c-idx)
                          (let [r-idx (get pivots-map c-idx)
                                row (nth rref-matrix r-idx)
                                constant (last row)
                                sum-free (reduce + 0 (for [f free-cols]
                                                       (* (get sol f) (nth row f))))]
                            (assoc sol c-idx (- constant sum-free)))
                          sol))
                      current-assignment
                      (sort (vec pivot-cols)))]

          ;; Validate: Are all press counts non-negative integers?
          (let [valid? (every? (fn [[_ v]] (and (integer? v) (>= v 0))) full-solution)
                current-total (when valid? (reduce + (vals full-solution)))
                new-best (if (and valid? (or (nil? best-total) (< current-total best-total)))
                           current-total
                           best-total)]

            ;; Generate next states for Free Variables
            (let [neighbors (for [f free-cols
                                  :let [curr-val (get current-assignment f)]
                                  ;; Bound Check: Don't press if we exceed max possible
                                  :when (< curr-val (nth bounds f))]
                              (assoc current-assignment f (inc curr-val)))

                  ;; Deduplicate: Remove states we've already seen
                  new-unique-neighbors (remove visited neighbors)]

              (recur (into rest-queue new-unique-neighbors)
                     (into visited new-unique-neighbors)
                     new-best))))))))

;; --- Updated Solver Wrapper ---

(defn solve-joltage-system [machine]
  ;; Strategy: steal underpands... use A*.
  (or
   (solve-machine-smart-memoized machine)
   (solve-machine-dfs machine)
   (solve-machine-astar machine)
   ))

(defn solve-all2 [input]
  (->> input
       (remove str/blank?)
       (map parse-joltage)
       (map solve-joltage-system)
       (reduce +)))

(let [args *command-line-args*]
  (if (= 1 (count args))
    (let [filename (first args)]
      (let [input (str/split-lines (slurp filename))]
        (time (println "Minimum total presses:" (solve-all input)))
        (time (println (str "Total minimum presses: " (solve-all2 input))))
        )
      )
    (println "Usage: clojure <script-name.clj> <input-file>")))
