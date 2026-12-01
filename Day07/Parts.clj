(ns beam-splitter
  (:require [clojure.string :as str]))

(defn overlay-beams [grid beams]
  (let [rows (count grid)
        cols (count (first grid))
        beam-locs (set (map (fn [{:keys [r c]}] [r c]) beams))]
    (str/join "\n"
      (for [r (range rows)]
        (apply str
          (for [c (range cols)]
            (if (beam-locs [r c])
              "|" ;; The Beam
              (get-in grid [r c]))))))))

(defn print-frame [tick grid beams splits]
  (println (str "\n--- Frame " tick " (Splits: " splits ") ---"))
  (println (overlay-beams grid beams))
  (flush))

;; --- Logic ---
(defn parse-grid [input]
  (mapv vec (str/split-lines input)))

(defn find-start [grid]
  (for [r (range (count grid))
        c (range (count (first grid)))
        :when (= \S (get-in grid [r c]))]
    {:r r :c c}))

(defn run-simulation [input]
  (let [grid (parse-grid input)
        start-beams (set (find-start grid))]

    (loop [beams start-beams
           splits 0
           tick 0]

      ;;(print-frame tick grid beams splits)

      (if (empty? beams)
        (println "\nStopped. Final Total Splits:" splits)

        (let [next-state
              (reduce (fn [acc {:keys [r c]}]
                        (let [next-r (inc r)
                              tile-below (get-in grid [next-r c])]

                          (cond
                            ;; 1. Hit Bottom -> Beam Dies (disappears)
                            (nil? tile-below)
                            acc ;; Return accumulator without adding this beam

                            ;; 2. Hit Splitter (^) -> Original Beam Dies, 2 New Born
                            (= \^ tile-below)
                            (-> acc
                                (update :splits inc)
                                ;; Spawn Left Child (at row+1, col-1)
                                (update :beams conj {:r next-r :c (dec c)})
                                ;; Spawn Right Child (at row+1, col+1)
                                (update :beams conj {:r next-r :c (inc c)})
                                ;; NOTE: We do NOT add {:r next-r :c c},
                                ;; so the central beam effectively stops here.
                                )

                            ;; 3. Empty Space -> Beam Continues
                            :else
                            (update acc :beams conj {:r next-r :c c}))))

                      ;; Initial accumulator for this frame
                      {:beams #{} :splits splits}
                      beams)]

          (recur (:beams next-state)
                 (:splits next-state)
                 (inc tick)))))))

(defn count-timelines [grid]
  (let [start-points (find-start grid)
        ;; We use an atom to cache results of specific coordinates
        ;; so we don't recalculate the same path 500 times.
        memo (atom {})]

    (letfn [(solve [r c]
              (if-let [cached (@memo [r c])]
                cached
                (let [next-r (inc r)
                      tile-below (get-in grid [next-r c])]

                  (let [result
                        (cond
                          ;; Case 1: The particle has exited the manifold (Success)
                          ;; (We reached past the bottom row)
                          (nil? tile-below)
                          1

                          ;; Case 2: Splitter (^)
                          ;; The timeline splits in two.
                          ;; Result = (Left Path Count) + (Right Path Count)
                          (= \^ tile-below)
                          (+ (solve next-r (dec c))
                             (solve next-r (inc c)))

                          ;; Case 3: Empty Space (.)
                          ;; The timeline continues straight down.
                          :else
                          (solve next-r c))]

                    ;; Cache and return
                    (swap! memo assoc [r c] result)
                    result))))]

      ;; Sum up the timelines for every starting point (usually just one S)
      (reduce + (map (fn [{:keys [r c]}] (solve r c)) start-points)))))

(defn count-timelines-fast [input]
  (let [grid (mapv vec (str/split-lines input))
        rows (count grid)
        cols (count (first grid))

        ;; 1. Find Start Column
        start-col (first (for [c (range cols)
                               :when (= \S (get-in grid [0 c]))]
                           c))]

    ;; 2. Process Row by Row
    ;; We maintain a map of {column-index -> count-of-timelines}
    ;; Initial state: {start-col 1}
    (loop [r 0
           counts {start-col 1}]

      (if (>= r (dec rows))
        ;; End of grid: Sum up all the values in our buckets
        (reduce + (vals counts))

        ;; Calculate next row's counts
        (let [next-counts
              (reduce-kv (fn [acc col count-val]
                           (let [tile-below (get-in grid [(inc r) col])]
                             (if (= \^ tile-below)
                               ;; Hit Splitter: Add current count to Left and Right
                               (-> acc
                                   (update (dec col) (fnil + 0) count-val)
                                   (update (inc col) (fnil + 0) count-val))

                               ;; Empty Space: Pass the count straight down
                               (update acc col (fnil + 0) count-val))))
                         {}
                         counts)]

          (recur (inc r) next-counts))))))

(let [args *command-line-args*]
  (if (= 1 (count args))
    (let [content (slurp (first args))]
      (run-simulation content)
      (println "Total Active Timelines:" (count-timelines-fast content))
      )
    (println "Usage: clojure <script-name.clj> <input-file>")))
