(defn track-intermediate-zeros
  "Performs the rotation tick-by-tick and counts every time the dial hits 0,
  including the final landing spot."
  [initial-position direction ticks initial-zero-count]
  (let [
        ; Determine the step direction (+1 for R, -1 for L)
        step-direction (case direction
                         \R 1
                         \L -1
                         0)
        ; Set up the initial state for the iteration
        initial-state {:position initial-position
                       :zero-count initial-zero-count}]

    ; Iterate from 1 up to the total number of ticks
    (loop [n 1                          ; Current tick count
           state initial-state]         ; Current dial state
      (if (> n ticks)
        ; Base case: Rotation is complete, return the final state
        state
        ; Recursive step: Perform one tick rotation
        (let [
              ; Calculate the new position after one step
              current-pos (:position state)

              ; Perform the single step rotation (mod 100)
              new-position (mod (+ current-pos step-direction) 100)

              ; Ensure the result of 'mod' is non-negative (Clojure's 'mod' can return negative results)
              new-position (if (neg? new-position)
                             (+ new-position 100)
                             new-position)

              ; Check if the new position is 0
              hit-zero? (= 0 new-position)

              ; Update the zero count
              new-zero-count (if hit-zero?
                               (inc (:zero-count state))
                               (:zero-count state))

              ; New state for the next iteration
              new-state {:position new-position
                         :zero-count new-zero-count}]

          ; Recurse with the next tick and the new state
          (recur (inc n) new-state))))))


(defn process-rotation
  "Processes a single rotation command (line) using the tick-by-tick counter."
  [state line]
  (let [^String line-trimmed (clojure.string/trim line)
        direction (first line-trimmed)
        ticks (Integer/parseInt (subs line-trimmed 1))]

    ; Delegate the rotation and counting to the new function
    (track-intermediate-zeros (:position state)
                              direction
                              ticks
                              (:zero-count state))))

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
        (println (str "Total Times Dial Read 0 (including intermediate hits): " (:zero-count final-state)))))
    (catch java.io.FileNotFoundException e
      (println (str "Error: File not found: " filename)))
    (catch Exception e
      (println (str "An error occurred: " (.getMessage e))))))

; Entry point for the script
(let [args *command-line-args*]
  (if (= 1 (count args))
    (run-dial-counter (first args))
    (println "Usage: clojure -M <script-name.clj> <input-file>")))
