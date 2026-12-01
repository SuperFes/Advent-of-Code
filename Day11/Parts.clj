(ns reactor-paths
  (:require [clojure.string :as str]))

(defn parse-input [data]
  "Parses the raw string input into a map (adjacency list).
   Example: {\"you\" [\"bbb\" \"ccc\"], \"bbb\" [\"ddd\" \"eee\"]...}"
  (reduce
    (fn [acc line]
      (if (str/blank? line)
        acc
        (let [[source targets-str] (str/split line #":" 2)
              source (str/trim source)
              targets (if (str/blank? targets-str)
                        []
                        (str/split (str/trim targets-str) #"\s+"))]
          (assoc acc source targets))))
    {}
    (str/split-lines data)))

(defn count-paths-with-constraints
  "Counts paths from start to end that visit all required nodes.
   Uses dynamic programming / memoization on [node visited-mask].
   mask bits: 1 for 'dac', 2 for 'fft'.
   Returns the integer count of valid paths."
  [graph start end]
  (let [memo (atom {})
        ;; Define bitmasks to track which devices we have visited
        DAC-BIT 1
        FFT-BIT 2
        FULL-MASK 3] ;; 1 + 2 = 3 (Both visited)
    (letfn [(dfs [node current-mask]
              (let [new-mask (cond
                               (= node "dac") (bit-or current-mask DAC-BIT)
                               (= node "fft") (bit-or current-mask FFT-BIT)
                               :else current-mask)]
                (if-let [cached (get @memo [node new-mask])]
                  cached
                  (let [result (if (= node end)
                                 (if (= new-mask FULL-MASK) 1 0)
                                 (reduce + 0
                                         (map #(dfs % new-mask)
                                              (get graph node []))))]
                    (swap! memo assoc [node new-mask] result)
                    result))))]
      (dfs start 0))))

(defn -main [args]
  (if (= 1 (count args))
    (let [filename (first args)]
      (let [input (slurp filename)
            graph (parse-input input)
            start-node "svr"
            end-node "out"]

        (println (str "Analyzing connections from '" start-node "' to '" end-node "'...\n"))

        (if (not (contains? graph start-node))
          (println (str "Error: Start node '" start-node "' not found in input."))
          (time (let [total-paths (count-paths-with-constraints graph start-node end-node)]
                  (println (str "Total paths found visiting both 'dac' and 'fft': " total-paths)))))))
    (println "Usage: clojure <script-name.clj> <input-file>")))

;; Run the main function
(-main *command-line-args*)
