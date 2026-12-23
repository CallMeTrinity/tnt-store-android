<?php

declare(strict_types=1);

namespace App\Controller;

use App\Dto\CodeRequest;
use App\Dto\VerifyRequest;
use App\Entity\User;
use App\Repository\UserRepository;
use App\Security\AccessTokenManager;
use App\Security\LoginCodeManager;
use Doctrine\ORM\EntityManagerInterface;
use Psr\Clock\ClockInterface;
use Psr\Log\LoggerInterface;
use Symfony\Component\HttpFoundation\JsonResponse;
use Symfony\Component\HttpFoundation\Request;
use Symfony\Component\HttpFoundation\Response;
use Symfony\Component\HttpKernel\Attribute\MapRequestPayload;
use Symfony\Component\HttpKernel\Exception\ServiceUnavailableHttpException;
use Symfony\Component\HttpKernel\Exception\TooManyRequestsHttpException;
use Symfony\Component\HttpKernel\Exception\UnauthorizedHttpException;
use Symfony\Component\Mailer\Exception\TransportExceptionInterface;
use Symfony\Component\RateLimiter\RateLimiterFactoryInterface;
use Symfony\Component\Routing\Attribute\Route;

#[Route('/v1/auth', format: 'json')]
final readonly class AuthController
{
    public function __construct(
        private LoginCodeManager $codes,
        private AccessTokenManager $tokens,
        private RateLimiterFactoryInterface $codePerEmailLimiter,
        private RateLimiterFactoryInterface $codePerIpLimiter,
        private RateLimiterFactoryInterface $codeGlobalLimiter,
        private RateLimiterFactoryInterface $verifyPerIpLimiter,
    ) {
    }

    /** Envoie un code. La réponse ne dit jamais si un compte existe déjà. */
    #[Route('/code', methods: ['POST'])]
    public function requestCode(
        #[MapRequestPayload] CodeRequest $payload,
        Request $request,
        LoggerInterface $logger,
    ): Response {
        $this->limit($this->codePerIpLimiter, $request->getClientIp());
        $this->limit($this->codePerEmailLimiter, $payload->email);
        $this->limit($this->codeGlobalLimiter, 'all');

        try {
            $this->codes->send($payload->email);
        } catch (TransportExceptionInterface $e) {
            $logger->error('Code de connexion non envoyé.', ['exception' => $e]);

            throw new ServiceUnavailableHttpException(message: 'Email non envoyé.', previous: $e);
        }

        return new Response(status: Response::HTTP_NO_CONTENT);
    }

    /** Échange un code contre un jeton. Le compte est créé à la première connexion. */
    #[Route('/verify', methods: ['POST'])]
    public function verify(
        #[MapRequestPayload] VerifyRequest $payload,
        Request $request,
        UserRepository $users,
        EntityManagerInterface $entityManager,
        ClockInterface $clock,
    ): JsonResponse {
        $this->limit($this->verifyPerIpLimiter, $request->getClientIp());

        if (!$this->codes->verify($payload->email, $payload->code)) {
            throw new UnauthorizedHttpException('Bearer', 'Code invalide ou expiré.');
        }

        $user = $users->findOneBy(['email' => $payload->email]);
        if (null === $user) {
            $user = new User($payload->email, $clock->now());
            $entityManager->persist($user);
        }

        return new JsonResponse(['token' => $this->tokens->create($user), 'email' => $user->getEmail()]);
    }

    private function limit(RateLimiterFactoryInterface $factory, ?string $key): void
    {
        $limit = $factory->create($key)->consume();
        if (!$limit->isAccepted()) {
            throw new TooManyRequestsHttpException(max(1, $limit->getRetryAfter()->getTimestamp() - time()), 'Trop de demandes.');
        }
    }
}
