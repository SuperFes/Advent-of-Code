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

(defn get-chars [s
             index]
  (set (subs s index)))

(defn getmaxcombo [s]
  (let [digits (map (comp #(Integer/parseInt %) str) s) ; Convert chars to ints
        n (count digits)]

    (loop [i (- n 2)
           max-right-digit (last digits)
           results []
           ]
      (if (< i 0)
        (reverse results)

        (let [current-digit (nth digits i)
              max-combo (+ (* current-digit 10) max-right-digit)
              new-max-right-digit (max max-right-digit current-digit)]
          (recur (dec i)
                 new-max-right-digit
                 (conj results max-combo)))))))

(defn getmaxcombo [s]
  (let [digits (map (comp #(Integer/parseInt %) str) s) ; Convert chars to ints
        n (count digits)]

    (loop [i (- n 2)
           max-right-digit (last digits)
           results []
           ]
      (if (< i 0)
        (reverse results)

        (let [current-digit (nth digits i)
              max-combo (+ (* current-digit 10) max-right-digit)
              new-max-right-digit (max max-right-digit current-digit)]
          (recur (dec i)
                 new-max-right-digit
                 (conj results max-combo)))))))

(defn getmaxcombo [s]
  (let [digits (map (comp #(Integer/parseInt %) str) s) ; Convert chars to ints
        n (count digits)]

    (loop [i (- n 12)
           max-right-digit (last digits)
           results []
           ]
      (if (< i 0)
        (reverse results)

        (let [current-digit (nth digits i)
              max-combo (+ (* current-digit 10) max-right-digit)
              new-max-right-digit (max max-right-digit current-digit)]
          (recur (dec i)
                 new-max-right-digit
                 (conj results max-combo)))))))

(let [args *command-line-args*]
  (if (= 1 (count args))
    (let [lines (get-lines (first args))]
      (let [total (reduce + (map getmax2 lines))]
        (println total)
        )
      )
    (println "Usage: clojure -M <script-name.clj> <input-file>")))
