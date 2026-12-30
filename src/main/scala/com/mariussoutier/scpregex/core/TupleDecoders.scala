package com.mariussoutier.scpregex.core

/** Decodes every group of a match. Each decoder adds one group to the previous one. */
private[core] trait TupleDecoders extends SingleDecoder {
  implicit def tuple2[A: GroupDecoder, B: GroupDecoder]: MatchDecoder[(A, B)] = MatchDecoder.single[A].and[B]

  implicit def tuple3[A: GroupDecoder, B: GroupDecoder, C: GroupDecoder]: MatchDecoder[(A, B, C)] =
    tuple2[A, B].and[C].map { case ((a, b), c) => (a, b, c) }

  implicit def tuple4[A: GroupDecoder, B: GroupDecoder, C: GroupDecoder, D: GroupDecoder]: MatchDecoder[(A, B, C, D)] =
    tuple3[A, B, C].and[D].map { case ((a, b, c), d) => (a, b, c, d) }

  implicit def tuple5[A: GroupDecoder, B: GroupDecoder, C: GroupDecoder, D: GroupDecoder, E: GroupDecoder]
      : MatchDecoder[(A, B, C, D, E)] =
    tuple4[A, B, C, D].and[E].map { case ((a, b, c, d), e) => (a, b, c, d, e) }

  implicit def tuple6[
      A: GroupDecoder,
      B: GroupDecoder,
      C: GroupDecoder,
      D: GroupDecoder,
      E: GroupDecoder,
      F: GroupDecoder
  ]: MatchDecoder[(A, B, C, D, E, F)] =
    tuple5[A, B, C, D, E].and[F].map { case ((a, b, c, d, e), f) => (a, b, c, d, e, f) }

  implicit def tuple7[
      A: GroupDecoder,
      B: GroupDecoder,
      C: GroupDecoder,
      D: GroupDecoder,
      E: GroupDecoder,
      F: GroupDecoder,
      G: GroupDecoder
  ]: MatchDecoder[(A, B, C, D, E, F, G)] =
    tuple6[A, B, C, D, E, F].and[G].map { case ((a, b, c, d, e, f), g) => (a, b, c, d, e, f, g) }

  implicit def tuple8[
      A: GroupDecoder,
      B: GroupDecoder,
      C: GroupDecoder,
      D: GroupDecoder,
      E: GroupDecoder,
      F: GroupDecoder,
      G: GroupDecoder,
      H: GroupDecoder
  ]: MatchDecoder[(A, B, C, D, E, F, G, H)] =
    tuple7[A, B, C, D, E, F, G].and[H].map { case ((a, b, c, d, e, f, g), h) => (a, b, c, d, e, f, g, h) }

  implicit def tuple9[
      A: GroupDecoder,
      B: GroupDecoder,
      C: GroupDecoder,
      D: GroupDecoder,
      E: GroupDecoder,
      F: GroupDecoder,
      G: GroupDecoder,
      H: GroupDecoder,
      I: GroupDecoder
  ]: MatchDecoder[(A, B, C, D, E, F, G, H, I)] =
    tuple8[A, B, C, D, E, F, G, H].and[I].map { case ((a, b, c, d, e, f, g, h), i) => (a, b, c, d, e, f, g, h, i) }

  implicit def tuple10[
      A: GroupDecoder,
      B: GroupDecoder,
      C: GroupDecoder,
      D: GroupDecoder,
      E: GroupDecoder,
      F: GroupDecoder,
      G: GroupDecoder,
      H: GroupDecoder,
      I: GroupDecoder,
      J: GroupDecoder
  ]: MatchDecoder[(A, B, C, D, E, F, G, H, I, J)] =
    tuple9[A, B, C, D, E, F, G, H, I].and[J].map { case ((a, b, c, d, e, f, g, h, i), j) =>
      (a, b, c, d, e, f, g, h, i, j)
    }

  implicit def tuple11[
      A: GroupDecoder,
      B: GroupDecoder,
      C: GroupDecoder,
      D: GroupDecoder,
      E: GroupDecoder,
      F: GroupDecoder,
      G: GroupDecoder,
      H: GroupDecoder,
      I: GroupDecoder,
      J: GroupDecoder,
      K: GroupDecoder
  ]: MatchDecoder[(A, B, C, D, E, F, G, H, I, J, K)] =
    tuple10[A, B, C, D, E, F, G, H, I, J].and[K].map { case ((a, b, c, d, e, f, g, h, i, j), k) =>
      (a, b, c, d, e, f, g, h, i, j, k)
    }

  implicit def tuple12[
      A: GroupDecoder,
      B: GroupDecoder,
      C: GroupDecoder,
      D: GroupDecoder,
      E: GroupDecoder,
      F: GroupDecoder,
      G: GroupDecoder,
      H: GroupDecoder,
      I: GroupDecoder,
      J: GroupDecoder,
      K: GroupDecoder,
      L: GroupDecoder
  ]: MatchDecoder[(A, B, C, D, E, F, G, H, I, J, K, L)] =
    tuple11[A, B, C, D, E, F, G, H, I, J, K].and[L].map { case ((a, b, c, d, e, f, g, h, i, j, k), l) =>
      (a, b, c, d, e, f, g, h, i, j, k, l)
    }

  implicit def tuple13[
      A: GroupDecoder,
      B: GroupDecoder,
      C: GroupDecoder,
      D: GroupDecoder,
      E: GroupDecoder,
      F: GroupDecoder,
      G: GroupDecoder,
      H: GroupDecoder,
      I: GroupDecoder,
      J: GroupDecoder,
      K: GroupDecoder,
      L: GroupDecoder,
      M: GroupDecoder
  ]: MatchDecoder[(A, B, C, D, E, F, G, H, I, J, K, L, M)] =
    tuple12[A, B, C, D, E, F, G, H, I, J, K, L].and[M].map { case ((a, b, c, d, e, f, g, h, i, j, k, l), m) =>
      (a, b, c, d, e, f, g, h, i, j, k, l, m)
    }

  implicit def tuple14[
      A: GroupDecoder,
      B: GroupDecoder,
      C: GroupDecoder,
      D: GroupDecoder,
      E: GroupDecoder,
      F: GroupDecoder,
      G: GroupDecoder,
      H: GroupDecoder,
      I: GroupDecoder,
      J: GroupDecoder,
      K: GroupDecoder,
      L: GroupDecoder,
      M: GroupDecoder,
      N: GroupDecoder
  ]: MatchDecoder[(A, B, C, D, E, F, G, H, I, J, K, L, M, N)] =
    tuple13[A, B, C, D, E, F, G, H, I, J, K, L, M].and[N].map { case ((a, b, c, d, e, f, g, h, i, j, k, l, m), n) =>
      (a, b, c, d, e, f, g, h, i, j, k, l, m, n)
    }

  implicit def tuple15[
      A: GroupDecoder,
      B: GroupDecoder,
      C: GroupDecoder,
      D: GroupDecoder,
      E: GroupDecoder,
      F: GroupDecoder,
      G: GroupDecoder,
      H: GroupDecoder,
      I: GroupDecoder,
      J: GroupDecoder,
      K: GroupDecoder,
      L: GroupDecoder,
      M: GroupDecoder,
      N: GroupDecoder,
      O: GroupDecoder
  ]: MatchDecoder[(A, B, C, D, E, F, G, H, I, J, K, L, M, N, O)] =
    tuple14[A, B, C, D, E, F, G, H, I, J, K, L, M, N].and[O].map {
      case ((a, b, c, d, e, f, g, h, i, j, k, l, m, n), o) => (a, b, c, d, e, f, g, h, i, j, k, l, m, n, o)
    }

  implicit def tuple16[
      A: GroupDecoder,
      B: GroupDecoder,
      C: GroupDecoder,
      D: GroupDecoder,
      E: GroupDecoder,
      F: GroupDecoder,
      G: GroupDecoder,
      H: GroupDecoder,
      I: GroupDecoder,
      J: GroupDecoder,
      K: GroupDecoder,
      L: GroupDecoder,
      M: GroupDecoder,
      N: GroupDecoder,
      O: GroupDecoder,
      P: GroupDecoder
  ]: MatchDecoder[(A, B, C, D, E, F, G, H, I, J, K, L, M, N, O, P)] =
    tuple15[A, B, C, D, E, F, G, H, I, J, K, L, M, N, O].and[P].map {
      case ((a, b, c, d, e, f, g, h, i, j, k, l, m, n, o), p) => (a, b, c, d, e, f, g, h, i, j, k, l, m, n, o, p)
    }

  implicit def tuple17[
      A: GroupDecoder,
      B: GroupDecoder,
      C: GroupDecoder,
      D: GroupDecoder,
      E: GroupDecoder,
      F: GroupDecoder,
      G: GroupDecoder,
      H: GroupDecoder,
      I: GroupDecoder,
      J: GroupDecoder,
      K: GroupDecoder,
      L: GroupDecoder,
      M: GroupDecoder,
      N: GroupDecoder,
      O: GroupDecoder,
      P: GroupDecoder,
      Q: GroupDecoder
  ]: MatchDecoder[(A, B, C, D, E, F, G, H, I, J, K, L, M, N, O, P, Q)] =
    tuple16[A, B, C, D, E, F, G, H, I, J, K, L, M, N, O, P].and[Q].map {
      case ((a, b, c, d, e, f, g, h, i, j, k, l, m, n, o, p), q) => (a, b, c, d, e, f, g, h, i, j, k, l, m, n, o, p, q)
    }

  implicit def tuple18[
      A: GroupDecoder,
      B: GroupDecoder,
      C: GroupDecoder,
      D: GroupDecoder,
      E: GroupDecoder,
      F: GroupDecoder,
      G: GroupDecoder,
      H: GroupDecoder,
      I: GroupDecoder,
      J: GroupDecoder,
      K: GroupDecoder,
      L: GroupDecoder,
      M: GroupDecoder,
      N: GroupDecoder,
      O: GroupDecoder,
      P: GroupDecoder,
      Q: GroupDecoder,
      R: GroupDecoder
  ]: MatchDecoder[(A, B, C, D, E, F, G, H, I, J, K, L, M, N, O, P, Q, R)] =
    tuple17[A, B, C, D, E, F, G, H, I, J, K, L, M, N, O, P, Q].and[R].map {
      case ((a, b, c, d, e, f, g, h, i, j, k, l, m, n, o, p, q), r) =>
        (a, b, c, d, e, f, g, h, i, j, k, l, m, n, o, p, q, r)
    }

  implicit def tuple19[
      A: GroupDecoder,
      B: GroupDecoder,
      C: GroupDecoder,
      D: GroupDecoder,
      E: GroupDecoder,
      F: GroupDecoder,
      G: GroupDecoder,
      H: GroupDecoder,
      I: GroupDecoder,
      J: GroupDecoder,
      K: GroupDecoder,
      L: GroupDecoder,
      M: GroupDecoder,
      N: GroupDecoder,
      O: GroupDecoder,
      P: GroupDecoder,
      Q: GroupDecoder,
      R: GroupDecoder,
      S: GroupDecoder
  ]: MatchDecoder[(A, B, C, D, E, F, G, H, I, J, K, L, M, N, O, P, Q, R, S)] =
    tuple18[A, B, C, D, E, F, G, H, I, J, K, L, M, N, O, P, Q, R].and[S].map {
      case ((a, b, c, d, e, f, g, h, i, j, k, l, m, n, o, p, q, r), s) =>
        (a, b, c, d, e, f, g, h, i, j, k, l, m, n, o, p, q, r, s)
    }

  implicit def tuple20[
      A: GroupDecoder,
      B: GroupDecoder,
      C: GroupDecoder,
      D: GroupDecoder,
      E: GroupDecoder,
      F: GroupDecoder,
      G: GroupDecoder,
      H: GroupDecoder,
      I: GroupDecoder,
      J: GroupDecoder,
      K: GroupDecoder,
      L: GroupDecoder,
      M: GroupDecoder,
      N: GroupDecoder,
      O: GroupDecoder,
      P: GroupDecoder,
      Q: GroupDecoder,
      R: GroupDecoder,
      S: GroupDecoder,
      T: GroupDecoder
  ]: MatchDecoder[(A, B, C, D, E, F, G, H, I, J, K, L, M, N, O, P, Q, R, S, T)] =
    tuple19[A, B, C, D, E, F, G, H, I, J, K, L, M, N, O, P, Q, R, S].and[T].map {
      case ((a, b, c, d, e, f, g, h, i, j, k, l, m, n, o, p, q, r, s), t) =>
        (a, b, c, d, e, f, g, h, i, j, k, l, m, n, o, p, q, r, s, t)
    }

  implicit def tuple21[
      A: GroupDecoder,
      B: GroupDecoder,
      C: GroupDecoder,
      D: GroupDecoder,
      E: GroupDecoder,
      F: GroupDecoder,
      G: GroupDecoder,
      H: GroupDecoder,
      I: GroupDecoder,
      J: GroupDecoder,
      K: GroupDecoder,
      L: GroupDecoder,
      M: GroupDecoder,
      N: GroupDecoder,
      O: GroupDecoder,
      P: GroupDecoder,
      Q: GroupDecoder,
      R: GroupDecoder,
      S: GroupDecoder,
      T: GroupDecoder,
      U: GroupDecoder
  ]: MatchDecoder[(A, B, C, D, E, F, G, H, I, J, K, L, M, N, O, P, Q, R, S, T, U)] =
    tuple20[A, B, C, D, E, F, G, H, I, J, K, L, M, N, O, P, Q, R, S, T].and[U].map {
      case ((a, b, c, d, e, f, g, h, i, j, k, l, m, n, o, p, q, r, s, t), u) =>
        (a, b, c, d, e, f, g, h, i, j, k, l, m, n, o, p, q, r, s, t, u)
    }

  implicit def tuple22[
      A: GroupDecoder,
      B: GroupDecoder,
      C: GroupDecoder,
      D: GroupDecoder,
      E: GroupDecoder,
      F: GroupDecoder,
      G: GroupDecoder,
      H: GroupDecoder,
      I: GroupDecoder,
      J: GroupDecoder,
      K: GroupDecoder,
      L: GroupDecoder,
      M: GroupDecoder,
      N: GroupDecoder,
      O: GroupDecoder,
      P: GroupDecoder,
      Q: GroupDecoder,
      R: GroupDecoder,
      S: GroupDecoder,
      T: GroupDecoder,
      U: GroupDecoder,
      V: GroupDecoder
  ]: MatchDecoder[(A, B, C, D, E, F, G, H, I, J, K, L, M, N, O, P, Q, R, S, T, U, V)] =
    tuple21[A, B, C, D, E, F, G, H, I, J, K, L, M, N, O, P, Q, R, S, T, U].and[V].map {
      case ((a, b, c, d, e, f, g, h, i, j, k, l, m, n, o, p, q, r, s, t, u), v) =>
        (a, b, c, d, e, f, g, h, i, j, k, l, m, n, o, p, q, r, s, t, u, v)
    }
}
