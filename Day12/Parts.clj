(ns north-pole-packing-opt
  (:require [clojure.string :as str]))

(set! *warn-on-reflection* true)

(defn parse-grid-to-coords [lines]
  (set (for [y (range (count lines))
             x (range (count (nth lines y)))
             :when (= \# (get (nth lines y) x))]
         [x y])))

(defn normalize [coords]
  (if (empty? coords) #{}
    (let [min-x (apply min (map first coords))
          min-y (apply min (map second coords))]
      (set (map (fn [[x y]] [(- x min-x) (- y min-y)]) coords)))))

(defn transform [coords op]
  (case op
    :rot90 (map (fn [[x y]] [(- y) x]) coords)
    :flip  (map (fn [[x y]] [(- x) y]) coords)
    coords))

(defn generate-variations [base-coords]
  (let [ops [:rot90 :rot90 :rot90 :flip :rot90 :rot90 :rot90]
        variations (reductions (fn [c op] (normalize (transform c op)))
                               (normalize base-coords) ops)]
    (distinct (map set variations))))

(defn coords->mask ^long [coords ^long width]
  (reduce (fn [^long acc [x y]]
            (bit-set acc (+ x (* y width))))
          0
          coords))

(defn generate-placements [shape-coords board-w board-h]
  (let [vars (generate-variations shape-coords)]
    (for [v vars
          :let [w (inc (apply max (map first v)))
                h (inc (apply max (map second v)))]
          :when (and (<= w board-w) (<= h board-h))
          dy (range (- (inc board-h) h))
          dx (range (- (inc board-w) w))]
      (let [shifted (map (fn [[x y]] [(+ x dx) (+ y dy)]) v)]
        (coords->mask shifted board-w)))))

(defn parse-input [input]
  (let [blocks (str/split (str/trim input) #"\n\n")
        [shape-blocks query-lines] ((juxt filter remove)
                                    #(re-find #"^\d+:$" (first (str/split-lines %)))
                                    blocks)
        raw-queries (mapcat str/split-lines query-lines)
        queries (filter #(re-find #"^\d+x\d+:" %) raw-queries)]
    {:shapes (into {} (for [b shape-blocks]
                        (let [lines (str/split-lines b)
                              id (Integer/parseInt (subs (first lines) 0 (str/index-of (first lines) ":")))]
                          [id (parse-grid-to-coords (rest lines))])))
     :queries (for [q queries]
                (let [[dim counts-str] (str/split q #": ")
                      [w h] (map #(Integer/parseInt %) (str/split dim #"x"))
                      counts (map #(Integer/parseInt %) (str/split (str/trim counts-str) #" "))]
                  {:w w :h h :counts (vec counts)}))}))

(def get-sorted-masks
  (memoize
    (fn [shape-coords board-w board-h]
      (long-array (sort (generate-placements shape-coords board-w board-h))))))

(defn check-3x3-capacity [w h counts]
  (let [total-pieces (reduce + counts)
        board-area (* w h)
        ;; How many 9-cell blocks fit in this area?
        max-pieces (quot board-area 9)]
    (<= total-pieces max-pieces)))

(defn solve-fast [{:keys [w h counts]} shape-map]
  ;; Check to see if there even room to begin with... ?
  (if (not (check-3x3-capacity w h counts))
    false
    (let [board-area (* w h) ;; This is the part where we're allowed to cheat, technically for the answer we can just return true
          total-piece-area (reduce + (map-indexed
                                      (fn [id count-needed]
                                        (* count-needed (count (get shape-map id))))
                                      counts))]
      (if (> total-piece-area board-area)
        false ;; IMPOSSIBLE: Pieces require more space than the board has.

        ;; If theoretically possible, run the solver:
        (let [;; Analyze Shapes & Sort by Size (Largest first = Fail fast)
              shape-stats (map (fn [id c] [id c (count (shape-map id))]) (range) counts)
              ;; Filter only requested shapes and sort
              groups (vec (sort-by (fn [[_ _ area]] (- area))
                                   (filter (fn [[_ c _]] (pos? c)) shape-stats)))

              num-groups (count groups)

              ;; Convert Masks to Primitive Java Long Arrays
              mask-arrays
              (vec (for [[id] groups]
                     (get-sorted-masks (get shape-map id) w h)))]

          ;; Recursive Solver with Primitive Loops
          ((fn backtrack [^long board-mask ^long group-idx ^long count-in-group ^long start-mask-idx]
             ;; Base Case: If we've processed all groups, we fit everything!
             (if (= group-idx num-groups)
               true
               (let [^longs masks (nth mask-arrays group-idx)
                     n (alength masks)]

                 ;; Inner Loop: Iterate strictly over the primitive array
                 (loop [i (int start-mask-idx)]
                   (if (>= i n)
                     false ;; Dead end: No valid placement found for this piece
                     (let [p-mask (aget masks i)]
                       ;; The core collision check: (board & mask) == 0
                       (if (zero? (bit-and board-mask p-mask))

                         ;; Valid placement found. Recurse.
                         (if
                             ;; Branch A: More of the SAME shape to place?
                             (if (> count-in-group 1)
                               ;; Recurse with decremented count.
                               ;; KEY: Pass (inc i) to force symmetry breaking
                               (backtrack (bit-or board-mask p-mask)
                                          group-idx
                                          (dec count-in-group)
                                          (inc i))

                               ;; Branch B: Done with this shape, move to NEXT group
                               (let [next-g (inc group-idx)]
                                 (if (< next-g num-groups)
                                   (backtrack (bit-or board-mask p-mask)
                                              next-g
                                              (long (second (nth groups next-g)))
                                              0)
                                   true))) ;; No next group? We are done.

                           true ;; Solution found
                           (recur (inc i))) ;; Backtrack failed, continue loop

                         ;; Collision detected, try next mask
                         (recur (inc i)))))))))
           ;; Initial Call
           0 0 (long (second (nth groups 0))) 0))))))

(defn count-valid-regions [input-str]
  (let [{:keys [shapes queries]} (parse-input input-str)
        total (count queries)
        counter (atom 0)]

    (println (str "Starting solve for " total " queries..."))

    ;; pmap for multi-core processing with Progress Logging
    (count (filter true?
             (pmap (fn [q]
                     (let [result (solve-fast q shapes)
                           current (swap! counter inc)
                           ;; Print update every 5%
                           step (max 1 (quot total 20))]
                       (when (or (zero? (mod current step))
                                 (= current total))
                         (println (format "[%3d%%] %d/%d queries processed"
                                          (long (* 100 (/ current total)))
                                          current
                                          total)))
                       result))
                   queries)))))

;; Run the solver on the input
(let [args *command-line-args*]
  (if (= 1 (count args))
    (let [filename (first args)]
      (let [input (slurp filename)]
        (println "Valid regions:" (count-valid-regions input))))
    (println "Usage: clojure <script-name.clj> <input-file>")))

(shutdown-agents)
