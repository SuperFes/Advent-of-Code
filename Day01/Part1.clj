(defn process-rotation
  "Processes a single rotation command (line) and updates the dial position and counter."
  [state line]
  (let [^String line-trimmed (clojure.string/trim line)
        direction (first line-trimmed)
        ticks (Integer/parseInt (subs line-trimmed 1))
        current-position (:position state)
        current-zero-count (:zero-count state)
        current-zero-count-plus (:zero-count-plus state)

        ; Calculate the new position
        new-position (mod (case direction
                           \R (+ current-position ticks)
                           \L (- current-position ticks)
                           ; Default to no change if direction is invalid, though input assumes L/R
                           current-position)
                          100)
        ; Ensure the result of 'mod' is non-negative (Clojure's 'mod' can return negative results)
        new-position (if (neg? new-position)
                       (+ new-position 100)
                       new-position)

        ; Update the zero count if the new position is 0
        new-zero-count (if (= 0 new-position)
                         (inc current-zero-count)
                         current-zero-count)]

    ; Return the updated state map
    {:position new-position
     :zero-count new-zero-count}))

(defn run-dial-counter
  "Main function to read the file and process all lines."
  [filename]
  (try
    (with-open [reader (clojure.java.io/reader filename)]
      ; Initial state: position 50, zero count 0
      (let [initial-state {:position 50 :zero-count 0}
            ; Reduce (loop) through the lines, applying 'process-rotation'
            final-state (reduce process-rotation
                                initial-state
                                (line-seq reader))]

        (println "--- Dial Rotation Complete ---")
        (println (str "Final Dial Position: " (:position final-state)))
        (println (str "Total Times Dial Read 0: " (:zero-count final-state)))))
    (catch java.io.FileNotFoundException e
      (println (str "Error: File not found: " filename)))
    (catch Exception e
      (println (str "An error occurred: " (.getMessage e))))))

; Entry point for the script
(let [args *command-line-args*]
  (if (= 1 (count args))
    (run-dial-counter (first args))
    (println "Usage: clojure -M <script-name.clj> <input-file>")))
